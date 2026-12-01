package com.faceconnect.app.camera

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.faceconnect.app.domain.model.FaceEnrollment
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.facemesh.FaceMeshDetection
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions
import kotlin.math.abs

enum class CaptureStep(val label: String, val instruction: String) {
    FRONT("Front", "Look straight at the camera"),
    RIGHT("Right", "Slowly turn your head to the right"),
    LEFT("Left", "Now turn your head to the left"),
    LIVE("Scan", "Point the camera at the face and hold for a few seconds"),
    BLINK("Blink", "Face the camera and blink slowly"),
    DONE("Done", "All done")
}

/**
 * ENROLL = sign-up scan (selfie): front ×3, right, left, then 3 blinks.
 * SEARCH = the lens: a 3–4 second live scan of the face at any angle up to ~50°, no blink.
 */
enum class ScanMode(
    val steps: List<CaptureStep>,
    val requiredBlinks: Int,
    val minFaceWidth: Float,
    val minSharpness: Double
) {
    ENROLL(listOf(CaptureStep.FRONT, CaptureStep.RIGHT, CaptureStep.LEFT, CaptureStep.BLINK), 3, 0.25f, 20.0),
    SEARCH(listOf(CaptureStep.LIVE), 0, 0.04f, 6.0)
}

data class EngineState(
    val step: CaptureStep = CaptureStep.FRONT,
    val hint: String = "Fit your face inside the oval",
    val holdProgress: Float = 0f,
    val blinkCount: Int = 0,
    val requiredBlinks: Int = 3,
    val message: String? = null
)

/**
 * Runs on the camera's analysis thread. For every frame it detects faces on-device (ML Kit — no
 * image leaves the phone), checks quality and pose, and turns good frames into 468-point 3D face
 * shapes (ML Kit Face Mesh). Several shapes are aligned in 3D and averaged into one template.
 *
 * Liveness:
 *  • Sign-up: active challenge — head turns + 3 blinks on one continuously tracked face.
 *  • Lens: passive check — the same face must be tracked continuously for ~3 seconds and show
 *    natural movement. This rejects frozen images, but is weaker than the blink challenge
 *    (a hand-held photo can pass). Neither is certified Presentation Attack Detection.
 */
class FaceEnrollmentEngine(
    private val mode: ScanMode,
    private val onState: (EngineState) -> Unit,
    private val onComplete: (FaceCaptureResult) -> Unit
) : ImageAnalysis.Analyzer {

    private val trackingDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(if (mode == ScanMode.SEARCH) 0.05f else 0.2f)
            .enableTracking()
            .build()
    )

    private val meshDetector = FaceMeshDetection.getClient(
        FaceMeshDetectorOptions.Builder()
            .setUseCase(FaceMeshDetectorOptions.FACE_MESH)
            .build()
    )

    // ---- State: touched only on the analysis thread ----
    private var step = mode.steps.first()
    private var holdFrames = 0
    private var trackingId: Int? = null
    private var startedAt = System.currentTimeMillis()
    private var rightSign = 0
    private var stepSamples = 0
    /** Lens captures (SEARCH) */
    private val samples = mutableListOf<FloatArray>()
    /** Sign-up captures (ENROLL) */
    private val frontSamples = mutableListOf<FloatArray>()
    private var rightShape: FloatArray? = null
    private var leftShape: FloatArray? = null
    private var thumbnail: Bitmap? = null
    private var eyesWereOpen = false
    private var closedSeen = false
    private var blinkCount = 0
    private var message: String? = null
    @Volatile private var finished = false

    // Live-scan (lens) state
    private var liveStartedAt = 0L
    private var lastSampleAt = 0L
    private var minYaw = 0f; private var maxYaw = 0f
    private var minPitch = 0f; private var maxPitch = 0f
    private var minRoll = 0f; private var maxRoll = 0f

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        if (finished) {
            image.close()
            return
        }
        try {
            val media = image.image ?: return
            val rotation = image.imageInfo.rotationDegrees
            val faces = Tasks.await(trackingDetector.process(InputImage.fromMediaImage(media, rotation)))
            val upright = rotation % 180 == 0
            val width = if (upright) image.width else image.height
            val height = if (upright) image.height else image.width
            onFrame(image, faces, width, height, rotation)
        } catch (e: Exception) {
            publish("Hold still…")
        } finally {
            image.close()
        }
    }

    private fun onFrame(image: ImageProxy, faces: List<Face>, width: Int, height: Int, rotation: Int) {
        if (mode == ScanMode.ENROLL && System.currentTimeMillis() - startedAt > TIMEOUT_MS) {
            restart("That took too long — let's start again.")
            return
        }
        if (faces.isEmpty()) {
            if (step == CaptureStep.LIVE) resetLive()
            return resetHold(if (mode == ScanMode.SEARCH) "Looking for a face…" else "No face found — fit your face inside the oval")
        }
        // Lens: if several people are in view, use the biggest (closest) face.
        val face = if (mode == ScanMode.SEARCH) {
            faces.maxBy { it.boundingBox.width() * it.boundingBox.height() }
        } else {
            if (faces.size > 1) return resetHold("Only one person should be in the frame")
            faces[0]
        }

        val id = face.trackingId
        if (id != null) {
            val known = trackingId
            when {
                known == null -> trackingId = id
                known != id && samples.isEmpty() && frontSamples.isEmpty() -> trackingId = id
                known != id && step == CaptureStep.LIVE -> {
                    resetLive()
                    trackingId = id
                }
                known != id -> {
                    restart("We lost track of the face — let's start again.")
                    return
                }
            }
        }

        qualityProblem(face, width, height, FaceImageUtils.meanLuma(image))?.let {
            if (step == CaptureStep.LIVE) resetLive()
            return resetHold(it)
        }

        when (step) {
            CaptureStep.BLINK -> handleBlink(face)
            CaptureStep.LIVE -> handleLive(image, face, rotation)
            else -> {
                poseProblem(face)?.let { return resetHold(it) }
                holdFrames++
                if (holdFrames < HOLD_FRAMES) {
                    publish("Hold still…", holdFrames / HOLD_FRAMES.toFloat())
                    return
                }
                captureEnrollStep(image, face, rotation)
            }
        }
    }

    private fun qualityProblem(face: Face, width: Int, height: Int, luma: Int): String? {
        val box = face.boundingBox
        val widthFraction = box.width() / width.toFloat()
        val cx = box.exactCenterX() / width
        val cy = box.exactCenterY() / height
        return when {
            luma < MIN_LUMA -> "Too dark — find more light"
            luma > MAX_LUMA -> "Too bright — avoid strong light on the face"
            widthFraction < mode.minFaceWidth ->
                if (mode == ScanMode.SEARCH) "Face too far — move a little closer" else "Move closer"
            widthFraction > 0.85f -> "Move a little farther away"
            mode == ScanMode.ENROLL && (abs(cx - 0.5f) > 0.2f || abs(cy - 0.5f) > 0.22f) ->
                "Center your face in the oval"
            else -> null
        }
    }

    private fun poseProblem(face: Face): String? {
        val yaw = face.headEulerAngleY
        val pitch = face.headEulerAngleX
        val roll = face.headEulerAngleZ
        if (abs(roll) > 12f) return "Keep your head upright"
        if (abs(pitch) > 12f) return "Keep your chin level"
        return when (step) {
            CaptureStep.FRONT -> when {
                abs(yaw) > 7f -> "Look straight at the camera"
                !eyesOpen(face) -> "Keep your eyes open"
                else -> null
            }
            CaptureStep.RIGHT -> when {
                abs(yaw) < MIN_TURN -> "Turn your head to the right"
                abs(yaw) > MAX_TURN -> "Not so far — turn back a little"
                else -> null
            }
            CaptureStep.LEFT -> {
                val sign = if (yaw > 0) 1 else -1
                when {
                    abs(yaw) < MIN_TURN -> "Turn your head to the left"
                    rightSign != 0 && sign == rightSign -> "Other way — turn to the left"
                    abs(yaw) > MAX_TURN -> "Not so far — turn back a little"
                    else -> null
                }
            }
            else -> null
        }
    }

    private fun eyesOpen(face: Face): Boolean =
        (face.leftEyeOpenProbability ?: 0f) > 0.6f && (face.rightEyeOpenProbability ?: 0f) > 0.6f

    /** Crop → blur check → Face Mesh → normalized 3D shape. Returns a hint string on failure. */
    private fun captureShape(image: ImageProxy, face: Face, rotation: Int): Pair<FloatArray?, Bitmap?> {
        val frame = FaceImageUtils.uprightBitmap(image, rotation)
        val tightCrop = FaceImageUtils.cropFace(frame, face.boundingBox, padding = 0.25f, minSize = 24)
            ?: return null to null
        if (FaceImageUtils.sharpness(tightCrop) < mode.minSharpness) return null to tightCrop
        // Face Mesh works best when the face fills a good part of the image, so for distant faces
        // the region around the face is cropped generously and enlarged before meshing.
        val meshInput = FaceImageUtils.cropFace(frame, face.boundingBox, padding = 0.8f, minSize = 24)
            ?.let { FaceImageUtils.upscaleTo(it, MESH_INPUT_SIZE) }
            ?: return null to tightCrop
        val mesh = Tasks.await(meshDetector.process(InputImage.fromBitmap(meshInput, 0)))
            .maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        return mesh?.let { FaceTemplateBuilder.fromMesh(it) } to tightCrop
    }

    // ---------------- Sign-up (ENROLL) ----------------

    private fun captureEnrollStep(image: ImageProxy, face: Face, rotation: Int) {
        val (shape, crop) = captureShape(image, face, rotation)
        if (shape == null) {
            return resetHold(if (crop == null) "Keep your face fully in view" else "Too blurry or unclear — hold still")
        }
        when (step) {
            CaptureStep.FRONT -> frontSamples += shape
            CaptureStep.RIGHT -> rightShape = shape
            CaptureStep.LEFT -> leftShape = shape
            else -> Unit
        }
        stepSamples++
        if (step == CaptureStep.FRONT && thumbnail == null && crop != null) {
            thumbnail = FaceImageUtils.selfieThumbnail(crop)
        }
        if (step == CaptureStep.RIGHT) rightSign = if (face.headEulerAngleY > 0) 1 else -1

        val needed = if (step == CaptureStep.FRONT) 3 else 1
        if (stepSamples < needed) {
            holdFrames = HOLD_FRAMES - 2 // quick follow-up capture
            publish("Hold still… $stepSamples of $needed", stepSamples / needed.toFloat())
            return
        }
        message = null
        holdFrames = 0
        stepSamples = 0
        step = mode.steps.getOrElse(mode.steps.indexOf(step) + 1) { CaptureStep.DONE }
        publish(step.instruction)
    }

    private fun handleBlink(face: Face) {
        if (abs(face.headEulerAngleY) > 30f) return publish("Face the camera, then blink")
        val left = face.leftEyeOpenProbability
        val right = face.rightEyeOpenProbability
        if (left == null || right == null) return publish("Keep your eyes in view")

        val open = minOf(left, right) > 0.7f
        val closed = maxOf(left, right) < 0.3f
        if (open) {
            if (closedSeen) {
                blinkCount++
                closedSeen = false
            }
            eyesWereOpen = true
        } else if (closed && eyesWereOpen) {
            closedSeen = true
            eyesWereOpen = false
        }

        if (blinkCount >= mode.requiredBlinks) finish()
        else publish("Blinks detected: $blinkCount of ${mode.requiredBlinks}")
    }

    // ---------------- Lens (SEARCH): 3–4 second live scan ----------------

    private fun handleLive(image: ImageProxy, face: Face, rotation: Int) {
        val yaw = face.headEulerAngleY
        val pitch = face.headEulerAngleX
        val roll = face.headEulerAngleZ
        if (abs(yaw) > 50f || abs(pitch) > 30f) {
            resetLive()
            return publish("Need to see more of the face")
        }

        val now = System.currentTimeMillis()
        if (liveStartedAt == 0L) {
            liveStartedAt = now
            minYaw = yaw; maxYaw = yaw; minPitch = pitch; maxPitch = pitch; minRoll = roll; maxRoll = roll
        }
        minYaw = minOf(minYaw, yaw); maxYaw = maxOf(maxYaw, yaw)
        minPitch = minOf(minPitch, pitch); maxPitch = maxOf(maxPitch, pitch)
        minRoll = minOf(minRoll, roll); maxRoll = maxOf(maxRoll, roll)

        if (now - lastSampleAt >= SAMPLE_INTERVAL_MS && samples.size < MAX_LIVE_SAMPLES) {
            val (shape, _) = captureShape(image, face, rotation)
            if (shape != null) {
                samples += shape
                lastSampleAt = now
            }
        }

        val elapsed = now - liveStartedAt
        val movement = maxOf(maxYaw - minYaw, maxPitch - minPitch, maxRoll - minRoll)
        val progress = (elapsed / LIVE_DURATION_MS.toFloat()).coerceAtMost(1f)

        when {
            elapsed >= LIVE_DURATION_MS && samples.size >= MIN_LIVE_SAMPLES && movement >= MIN_LIVE_MOVEMENT -> finish()
            elapsed >= LIVE_TIMEOUT_MS -> {
                resetLive()
                publish("Couldn't confirm a live face — the face should move naturally. Trying again…")
            }
            else -> publish("Scanning… hold steady", progress)
        }
    }

    private fun resetLive() {
        liveStartedAt = 0L
        lastSampleAt = 0L
        samples.forEach { it.fill(0f) }
        samples.clear()
    }

    // ---------------- Finish ----------------

    private fun finish() {
        val template: FloatArray?
        val consistency: Float
        if (mode == ScanMode.ENROLL) {
            val front = FaceShape3D.averageAligned(frontSamples)
            val right = rightShape
            val left = leftShape
            if (front == null || right == null || left == null || thumbnail == null) {
                restart("Something went wrong — let's start again.")
                return
            }
            template = FaceTemplateBuilder.pack(listOf(front, right, left))
            // How much this person's own front captures differ from their average shape.
            consistency = frontSamples.mapNotNull { FaceShape3D.robustDistance(it, front) }
                .average().toFloat().let { if (it.isNaN()) 0f else it }
        } else {
            if (samples.isEmpty()) {
                restart("Something went wrong — let's start again.")
                return
            }
            // Every lens capture is compared separately; the median result is used.
            template = FaceTemplateBuilder.pack(samples)
            consistency = 0f
        }
        finished = true
        step = CaptureStep.DONE
        clearShapes()
        publish("Done")
        onComplete(
            FaceCaptureResult(
                enrollment = FaceEnrollment(
                    template = template,
                    templateVersion = FaceTemplateBuilder.VERSION,
                    consistency = consistency,
                    livenessMethod = if (mode == ScanMode.ENROLL)
                        "active-challenge-v2 (poses + 3 blinks on one tracked face; not certified PAD)"
                    else
                        "passive-live-v1 (3 s continuous tracking + natural movement; not certified PAD)",
                    livenessPassed = true,
                    posesCaptured = mode.steps.filter { it != CaptureStep.BLINK }.map { it.label.lowercase() }
                ),
                thumbnail = thumbnail
            )
        )
    }

    private fun clearShapes() {
        samples.forEach { it.fill(0f) }
        samples.clear()
        frontSamples.forEach { it.fill(0f) }
        frontSamples.clear()
        rightShape?.fill(0f); rightShape = null
        leftShape?.fill(0f); leftShape = null
    }

    /** Must be called on the analysis executor. */
    fun restart(reason: String?) {
        step = mode.steps.first()
        holdFrames = 0
        stepSamples = 0
        trackingId = null
        startedAt = System.currentTimeMillis()
        rightSign = 0
        resetLive()
        clearShapes()
        thumbnail = null
        eyesWereOpen = false
        closedSeen = false
        blinkCount = 0
        message = reason
        finished = false
        publish(step.instruction)
    }

    fun close() {
        trackingDetector.close()
        meshDetector.close()
    }

    private fun resetHold(hint: String) {
        holdFrames = 0
        publish(hint)
    }

    private fun publish(hint: String, progress: Float = 0f) {
        onState(EngineState(step, hint, progress, blinkCount, mode.requiredBlinks, message))
    }

    private companion object {
        const val HOLD_FRAMES = 5
        const val TIMEOUT_MS = 90_000L
        const val MIN_LUMA = 40
        const val MAX_LUMA = 225
        const val MIN_TURN = 18f
        const val MAX_TURN = 45f
        const val MESH_INPUT_SIZE = 640

        const val LIVE_DURATION_MS = 3_000L
        const val LIVE_TIMEOUT_MS = 8_000L
        const val SAMPLE_INTERVAL_MS = 300L
        const val MIN_LIVE_SAMPLES = 5
        const val MAX_LIVE_SAMPLES = 12
        const val MIN_LIVE_MOVEMENT = 1.0f
    }
}
