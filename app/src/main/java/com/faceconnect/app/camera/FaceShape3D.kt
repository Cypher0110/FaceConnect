package com.faceconnect.app.camera

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 3D face-shape maths. A shape is a flat FloatArray [x0,y0,z0, x1,y1,z1, ...].
 *
 * Comparison uses full 3D Procrustes alignment (Horn's quaternion method): one shape is moved,
 * rotated in 3D and scaled onto the other before measuring the difference. That makes the
 * comparison independent of where the face was, how big it was (distance from the camera)
 * and which way the head was turned — so a side view can be compared with a front enrollment.
 */
object FaceShape3D {

    /** Centre on the mean point and scale to unit size. */
    fun normalize(shape: FloatArray): FloatArray? {
        val n = shape.size / 3
        if (n < 3 || shape.size % 3 != 0) return null
        var cx = 0.0; var cy = 0.0; var cz = 0.0
        for (i in 0 until n) { cx += shape[3 * i]; cy += shape[3 * i + 1]; cz += shape[3 * i + 2] }
        cx /= n; cy /= n; cz /= n
        val out = FloatArray(shape.size)
        var norm = 0.0
        for (i in 0 until n) {
            val x = shape[3 * i] - cx; val y = shape[3 * i + 1] - cy; val z = shape[3 * i + 2] - cz
            out[3 * i] = x.toFloat(); out[3 * i + 1] = y.toFloat(); out[3 * i + 2] = z.toFloat()
            norm += x * x + y * y + z * z
        }
        val len = sqrt(norm)
        if (len < 1e-9) return null
        for (i in out.indices) out[i] = (out[i] / len).toFloat()
        return out
    }

    /**
     * Procrustes distance between two normalized shapes (0 = identical shape).
     * Roughly the leftover difference as a fraction of face size, after the best 3D alignment.
     */
    fun distance(a: FloatArray, b: FloatArray): Float? {
        if (a.isEmpty() || a.size != b.size) return null
        val (lambda, _) = horn(a, b)
        return sqrt(max(0.0, 1.0 - lambda * lambda)).toFloat()
    }

    /**
     * Robust distance: aligns the two faces, ignores the [keep]-complement of points that differ
     * most (usually mouth, eyes and eyebrows, which change with expression), re-aligns on the
     * remaining stable points and measures again. Same person with a different expression stays
     * close; a different person stays far.
     */
    fun robustDistance(a: FloatArray, b: FloatArray, keep: Float = 0.75f, iterations: Int = 2): Float? {
        if (a.isEmpty() || a.size != b.size) return null
        val n = a.size / 3
        var idx = IntArray(n) { it }
        repeat(iterations) {
            val sa = subset(a, idx)
            val sb = subset(b, idx)
            val ca = centroid(sa); val cb = centroid(sb)
            val na = scaleOf(sa, ca); val nb = scaleOf(sb, cb)
            if (na < 1e-9 || nb < 1e-9) return null
            val an = normalize(sa) ?: return null
            val bn = normalize(sb) ?: return null
            val (lambda, r) = horn(an, bn)
            // Residual of every point under the transform fitted on the current subset.
            val residuals = DoubleArray(n) { i ->
                val x = (a[3 * i] - ca[0]) / na; val y = (a[3 * i + 1] - ca[1]) / na; val z = (a[3 * i + 2] - ca[2]) / na
                val tx = lambda * (r[0] * x + r[1] * y + r[2] * z)
                val ty = lambda * (r[3] * x + r[4] * y + r[5] * z)
                val tz = lambda * (r[6] * x + r[7] * y + r[8] * z)
                val dx = tx - (b[3 * i] - cb[0]) / nb
                val dy = ty - (b[3 * i + 1] - cb[1]) / nb
                val dz = tz - (b[3 * i + 2] - cb[2]) / nb
                dx * dx + dy * dy + dz * dz
            }
            val keepCount = (n * keep).toInt().coerceAtLeast(3)
            idx = (0 until n).sortedBy { residuals[it] }.take(keepCount).sorted().toIntArray()
        }
        val fa = normalize(subset(a, idx)) ?: return null
        val fb = normalize(subset(b, idx)) ?: return null
        return distance(fa, fb)
    }

    private fun subset(shape: FloatArray, idx: IntArray): FloatArray {
        val out = FloatArray(idx.size * 3)
        idx.forEachIndexed { k, i ->
            out[3 * k] = shape[3 * i]; out[3 * k + 1] = shape[3 * i + 1]; out[3 * k + 2] = shape[3 * i + 2]
        }
        return out
    }

    private fun centroid(shape: FloatArray): DoubleArray {
        val n = shape.size / 3
        val c = DoubleArray(3)
        for (i in 0 until n) { c[0] += shape[3 * i]; c[1] += shape[3 * i + 1]; c[2] += shape[3 * i + 2] }
        for (k in 0..2) c[k] /= n
        return c
    }

    private fun scaleOf(shape: FloatArray, c: DoubleArray): Double {
        var sum = 0.0
        for (i in 0 until shape.size / 3) {
            val x = shape[3 * i] - c[0]; val y = shape[3 * i + 1] - c[1]; val z = shape[3 * i + 2] - c[2]
            sum += x * x + y * y + z * z
        }
        return sqrt(sum)
    }

    /** Rotates and scales normalized shape [a] onto normalized shape [b]. */
    fun alignTo(a: FloatArray, b: FloatArray): FloatArray {
        val (lambda, r) = horn(a, b)
        val n = a.size / 3
        val out = FloatArray(a.size)
        for (i in 0 until n) {
            val x = a[3 * i].toDouble(); val y = a[3 * i + 1].toDouble(); val z = a[3 * i + 2].toDouble()
            out[3 * i] = (lambda * (r[0] * x + r[1] * y + r[2] * z)).toFloat()
            out[3 * i + 1] = (lambda * (r[3] * x + r[4] * y + r[5] * z)).toFloat()
            out[3 * i + 2] = (lambda * (r[6] * x + r[7] * y + r[8] * z)).toFloat()
        }
        return out
    }

    /** Aligns every sample to the first one, averages them, and re-normalizes. */
    fun averageAligned(samples: List<FloatArray>): FloatArray? {
        val ref = samples.firstOrNull() ?: return null
        val sum = DoubleArray(ref.size)
        var count = 0
        for (s in samples) {
            if (s.size != ref.size) continue
            val aligned = if (s === ref) s else alignTo(s, ref)
            for (i in sum.indices) sum[i] += aligned[i]
            count++
        }
        if (count == 0) return null
        return normalize(FloatArray(sum.size) { (sum[it] / count).toFloat() })
    }

    /** Horn (1987): returns (largest eigenvalue, row-major 3×3 rotation taking a onto b). */
    private fun horn(a: FloatArray, b: FloatArray): Pair<Double, DoubleArray> {
        var sxx = 0.0; var sxy = 0.0; var sxz = 0.0
        var syx = 0.0; var syy = 0.0; var syz = 0.0
        var szx = 0.0; var szy = 0.0; var szz = 0.0
        val n = a.size / 3
        for (i in 0 until n) {
            val ax = a[3 * i].toDouble(); val ay = a[3 * i + 1].toDouble(); val az = a[3 * i + 2].toDouble()
            val bx = b[3 * i].toDouble(); val by = b[3 * i + 1].toDouble(); val bz = b[3 * i + 2].toDouble()
            sxx += ax * bx; sxy += ax * by; sxz += ax * bz
            syx += ay * bx; syy += ay * by; syz += ay * bz
            szx += az * bx; szy += az * by; szz += az * bz
        }
        val m = arrayOf(
            doubleArrayOf(sxx + syy + szz, syz - szy, szx - sxz, sxy - syx),
            doubleArrayOf(syz - szy, sxx - syy - szz, sxy + syx, szx + sxz),
            doubleArrayOf(szx - sxz, sxy + syx, -sxx + syy - szz, syz + szy),
            doubleArrayOf(sxy - syx, szx + sxz, syz + szy, -sxx - syy + szz)
        )
        val (values, vectors) = jacobiEigen(m)
        var k = 0
        for (i in 1..3) if (values[i] > values[k]) k = i
        val q0 = vectors[0][k]; val q1 = vectors[1][k]; val q2 = vectors[2][k]; val q3 = vectors[3][k]
        val r = doubleArrayOf(
            q0 * q0 + q1 * q1 - q2 * q2 - q3 * q3, 2 * (q1 * q2 - q0 * q3), 2 * (q1 * q3 + q0 * q2),
            2 * (q1 * q2 + q0 * q3), q0 * q0 - q1 * q1 + q2 * q2 - q3 * q3, 2 * (q2 * q3 - q0 * q1),
            2 * (q1 * q3 - q0 * q2), 2 * (q2 * q3 + q0 * q1), q0 * q0 - q1 * q1 - q2 * q2 + q3 * q3
        )
        return values[k] to r
    }

    /** Cyclic Jacobi eigen-decomposition of a symmetric 4×4 matrix (columns of V are eigenvectors). */
    private fun jacobiEigen(input: Array<DoubleArray>): Pair<DoubleArray, Array<DoubleArray>> {
        val n = 4
        val a = Array(n) { input[it].copyOf() }
        val v = Array(n) { i -> DoubleArray(n) { j -> if (i == j) 1.0 else 0.0 } }
        repeat(60) {
            var off = 0.0
            for (i in 0 until n) for (j in 0 until n) if (i != j) off += a[i][j] * a[i][j]
            if (off < 1e-20) return@repeat
            for (p in 0 until n - 1) for (q in p + 1 until n) {
                if (abs(a[p][q]) < 1e-15) continue
                val theta = (a[q][q] - a[p][p]) / (2 * a[p][q])
                val t = (if (theta >= 0) 1.0 else -1.0) / (abs(theta) + sqrt(theta * theta + 1))
                val c = 1 / sqrt(t * t + 1)
                val s = t * c
                for (k in 0 until n) {
                    val akp = a[k][p]; val akq = a[k][q]
                    a[k][p] = c * akp - s * akq; a[k][q] = s * akp + c * akq
                }
                for (k in 0 until n) {
                    val apk = a[p][k]; val aqk = a[q][k]
                    a[p][k] = c * apk - s * aqk; a[q][k] = s * apk + c * aqk
                }
                for (k in 0 until n) {
                    val vkp = v[k][p]; val vkq = v[k][q]
                    v[k][p] = c * vkp - s * vkq; v[k][q] = s * vkp + c * vkq
                }
            }
        }
        return DoubleArray(n) { a[it][it] } to v
    }
}
