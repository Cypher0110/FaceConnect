package com.faceconnect.app.camera

import com.google.mlkit.vision.facemesh.FaceMesh

/**
 * Builds 3D face shapes from Google ML Kit Face Mesh: 468 points, each with x, y and an estimated
 * depth z, normalized (centred, unit size).
 *
 * A stored template holds three shapes back-to-back — front (average of 3), right and left — so a
 * lens scan from the side can be compared with the closest sign-up angle.
 *
 * Note: this is face *shape*. It can tell apart a small group of people, but it is not a secure or
 * certified identification method — that needs a licensed recognition provider (Phase 4).
 */
object FaceTemplateBuilder {

    const val VERSION = "mlkit-facemesh3d-v2"
    const val MESH_POINTS = 468
    const val SHAPE_FLOATS = MESH_POINTS * 3

    fun fromMesh(mesh: FaceMesh): FloatArray? {
        val points = mesh.allPoints.sortedBy { it.index }
        if (points.size != MESH_POINTS) return null
        val raw = FloatArray(SHAPE_FLOATS)
        points.forEachIndexed { i, p ->
            raw[3 * i] = p.position.x
            raw[3 * i + 1] = p.position.y
            raw[3 * i + 2] = p.position.z
        }
        return FaceShape3D.normalize(raw)
    }

    /** Joins several shapes into one array (template or lens query). */
    fun pack(shapes: List<FloatArray>): FloatArray {
        val out = FloatArray(shapes.size * SHAPE_FLOATS)
        shapes.forEachIndexed { k, s -> s.copyInto(out, k * SHAPE_FLOATS) }
        return out
    }

    /** Splits a packed array back into shapes. */
    fun unpack(packed: FloatArray): List<FloatArray> =
        (0 until packed.size / SHAPE_FLOATS).map { k -> packed.copyOfRange(k * SHAPE_FLOATS, (k + 1) * SHAPE_FLOATS) }
}

/** Compares a lens scan with a stored template. Smaller = more similar. */
object FaceMatcher {

    /**
     * For every lens capture, take its distance to the closest sign-up angle (front, right or left);
     * the result is the median over all captures, so one bad frame can't spoil the match.
     */
    fun distance(queryPacked: FloatArray, templatePacked: FloatArray): Float? {
        val queries = FaceTemplateBuilder.unpack(queryPacked)
        val angles = FaceTemplateBuilder.unpack(templatePacked)
        if (queries.isEmpty() || angles.isEmpty()) return null
        val perQuery = queries.mapNotNull { q -> angles.mapNotNull { t -> FaceShape3D.robustDistance(q, t) }.minOrNull() }
        if (perQuery.isEmpty()) return null
        val sorted = perQuery.sorted()
        return sorted[sorted.size / 2]
    }

    /**
     * Personal match limit from how consistent the person's own sign-up captures were,
     * kept within a sensible range.
     */
    fun limitFor(consistency: Float): Float = (5f * consistency + 0.03f).coerceIn(MIN_LIMIT, MAX_LIMIT)

    const val MIN_LIMIT = 0.06f
    const val MAX_LIMIT = 0.14f

    /** The next-closest person must be at least this many times farther away than the best. */
    const val MIN_RATIO = 1.15f

}
