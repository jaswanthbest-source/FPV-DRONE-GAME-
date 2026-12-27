package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex mesh data:
 * Position (3f) + Normal (3f) + UV (2f) = 8 floats per vertex.
 */
class MeshData(
    val vertices: FloatArray,
    val indices: ShortArray
)

/**
 * Terrain vertex mesh data:
 * Position (3f) + Normal (3f) + StreamMask/AO (2f) = 8 floats per vertex.
 */
object GeometryBuilders {

    /** Creates a tapered tree trunk with subtle root flare at the base for teak/banyan realism */
    fun buildTaperedTrunk(
        radialSegs: Int = 10,
        heightSegs: Int = 6,
        topRadius: Float = 0.56f,
        bottomRadius: Float = 1.0f,
        flareAmount: Float = 0.42f,
        fluteFrequency: Float = 5f,
        fluteDepth: Float = 0.08f
    ): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        for (yIdx in 0..heightSegs) {
            val v = yIdx.toFloat() / heightSegs
            val flare = if (v < 0.25f) {
                val ft = 1f - (v / 0.25f)
                ft * ft * flareAmount
            } else 0f
            val baseR = bottomRadius * (1f - v) + topRadius * v + flare

            for (rIdx in 0..radialSegs) {
                val u = rIdx.toFloat() / radialSegs
                val theta = u * (2f * PI.toFloat())
                val flute = sin(theta * fluteFrequency) * fluteDepth * (1f - v * 0.65f)
                val r = baseR + flute
                val x = cos(theta) * r
                val z = sin(theta) * r
                val nx = cos(theta)
                val nz = sin(theta)
                val ny = 0.14f
                val nl = sqrt(nx * nx + ny * ny + nz * nz)
                verts.add(x); verts.add(v); verts.add(z)
                verts.add(nx / nl); verts.add(ny / nl); verts.add(nz / nl)
                verts.add(u); verts.add(v * 4f)
            }
        }

        val stride = radialSegs + 1
        for (yIdx in 0 until heightSegs) {
            for (rIdx in 0 until radialSegs) {
                val a = (yIdx * stride + rIdx).toShort()
                val b = ((yIdx + 1) * stride + rIdx).toShort()
                val c = ((yIdx + 1) * stride + rIdx + 1).toShort()
                val d = (yIdx * stride + rIdx + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Organic sculpted foliage crown dome (bumpy layered canopy instead of flat sphere!) */
    fun buildCanopyCluster(rings: Int = 8, segs: Int = 12, bumpy: Float = 0.24f): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        for (r in 0..rings) {
            val v = r.toFloat() / rings
            val phi = v * PI.toFloat()
            val sp = sin(phi)
            val cp = cos(phi)
            for (s in 0..segs) {
                val u = s.toFloat() / segs
                val theta = u * 2f * PI.toFloat()
                val bump = 1f + bumpy * sin(theta * 3f + phi * 2.5f) * cos(theta * 2f - phi * 3f)
                val yFlat = if (cp < 0f) cp * 0.55f else cp * 0.95f
                val px = sp * cos(theta) * bump
                val py = yFlat * bump
                val pz = sp * sin(theta) * bump
                val nl = sqrt(px * px + py * py + pz * pz).coerceAtLeast(1e-4f)
                verts.add(px); verts.add(py); verts.add(pz)
                verts.add(px / nl); verts.add((py / nl + 0.35f).coerceIn(-1f, 1f)); verts.add(pz / nl)
                verts.add(u); verts.add(v)
            }
        }

        val stride = segs + 1
        for (r in 0 until rings) {
            for (s in 0 until segs) {
                val a = (r * stride + s).toShort()
                val b = ((r + 1) * stride + s).toShort()
                val c = ((r + 1) * stride + s + 1).toShort()
                val d = (r * stride + s + 1).toShort()
                inds.add(a); inds.add(d); inds.add(b)
                inds.add(b); inds.add(d); inds.add(c)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Segmented gently arching bamboo stalk (nodes bulged slightly along Y = 0..1) */
    fun buildBambooCulm(radialSegs: Int = 6, heightSegs: Int = 10): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        for (yIdx in 0..heightSegs) {
            val v = yIdx.toFloat() / heightSegs
            val taper = 1f - v * 0.48f
            val nodeBulge = if (yIdx % 2 == 1) 1.18f else 0.96f
            val r = taper * nodeBulge
            val archZ = v * v * 1.1f // gentle tropical curve outward
            for (rIdx in 0..radialSegs) {
                val u = rIdx.toFloat() / radialSegs
                val theta = u * 2f * PI.toFloat()
                val nx = cos(theta)
                val nz = sin(theta)
                verts.add(nx * r); verts.add(v); verts.add(nz * r + archZ)
                verts.add(nx); verts.add(0.08f); verts.add(nz)
                verts.add(u); verts.add(v * 6f)
            }
        }

        val stride = radialSegs + 1
        for (yIdx in 0 until heightSegs) {
            for (rIdx in 0 until radialSegs) {
                val a = (yIdx * stride + rIdx).toShort()
                val b = ((yIdx + 1) * stride + rIdx).toShort()
                val c = ((yIdx + 1) * stride + rIdx + 1).toShort()
                val d = (yIdx * stride + rIdx + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Crossed hanging vine strand hanging downward from Y = 0 to Y = -1 with leaf bumps */
    fun buildHangingVine(segments: Int = 8): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        var vCursor = 0

        for (plane in 0..1) {
            val angle = plane * (PI.toFloat() * 0.5f)
            val dx = cos(angle)
            val dz = sin(angle)
            val nx = -dz
            val nz = dx

            for (s in 0..segments) {
                val t = s.toFloat() / segments // 0 at anchor top, 1 at bottom tip
                val y = -t
                val width = (0.34f + 0.52f * sin(t * 14f + plane).coerceAtLeast(0f)) * (1f - t * 0.35f)
                val wave = sin(t * 4.5f + plane * 1.2f) * 0.35f

                verts.add(-dx * width + wave * nx); verts.add(y); verts.add(-dz * width + wave * nz)
                verts.add(nx); verts.add(0.15f); verts.add(nz)
                verts.add(0f); verts.add(t)

                verts.add(dx * width + wave * nx); verts.add(y); verts.add(dz * width + wave * nz)
                verts.add(nx); verts.add(0.15f); verts.add(nz)
                verts.add(1f); verts.add(t)
            }

            for (s in 0 until segments) {
                val a = (vCursor + s * 2).toShort()
                val b = (vCursor + s * 2 + 1).toShort()
                val c = (vCursor + (s + 1) * 2).toShort()
                val d = (vCursor + (s + 1) * 2 + 1).toShort()
                inds.add(a); inds.add(c); inds.add(b)
                inds.add(b); inds.add(c); inds.add(d)
            }
            vCursor += (segments + 1) * 2
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Lush arching radial jungle fern rosette (7 curved fronds fanning outward) */
    fun buildFernRosette(fronds: Int = 7): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        var cursor = 0

        for (f in 0 until fronds) {
            val a = (f.toFloat() / fronds) * 2f * PI.toFloat() + (f % 2) * 0.18f
            val dirX = cos(a)
            val dirZ = sin(a)
            val sideX = -dirZ
            val sideZ = dirX
            val len = 0.85f + (f % 3) * 0.18f
            val hPeak = 0.65f + (f % 2) * 0.22f

            val steps = 4
            for (s in 0..steps) {
                val t = s.toFloat() / steps
                val dist = t * len
                val y = sin(t * PI.toFloat() * 0.82f) * hPeak
                val w = sin(t * PI.toFloat()).coerceAtLeast(0.06f) * 0.26f

                val cx = dirX * dist
                val cz = dirZ * dist
                val nx = -dirX * (t - 0.3f) * 0.5f
                val nz = -dirZ * (t - 0.3f) * 0.5f
                val nl = sqrt(nx * nx + 1f + nz * nz)

                verts.add(cx - sideX * w); verts.add(y); verts.add(cz - sideZ * w)
                verts.add(nx / nl); verts.add(1f / nl); verts.add(nz / nl)
                verts.add(0f); verts.add(t)

                verts.add(cx + sideX * w); verts.add(y); verts.add(cz + sideZ * w)
                verts.add(nx / nl); verts.add(1f / nl); verts.add(nz / nl)
                verts.add(1f); verts.add(t)
            }
            for (s in 0 until steps) {
                val a0 = (cursor + s * 2).toShort()
                val b0 = (cursor + s * 2 + 1).toShort()
                val c0 = (cursor + (s + 1) * 2).toShort()
                val d0 = (cursor + (s + 1) * 2 + 1).toShort()
                inds.add(a0); inds.add(b0); inds.add(c0)
                inds.add(b0); inds.add(d0); inds.add(c0)
            }
            cursor += (steps + 1) * 2
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Angular displaced mossy river rock/boulder */
    fun buildRock(rings: Int = 6, segs: Int = 8): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (r in 0..rings) {
            val v = r.toFloat() / rings
            val phi = v * PI.toFloat()
            for (s in 0..segs) {
                val u = s.toFloat() / segs
                val theta = u * 2f * PI.toFloat()
                val n1 = sin(theta * 3f + phi * 2f) * 0.16f
                val n2 = cos(theta * 2f - phi * 4f) * 0.12f
                val rad = 1f + n1 + n2
                val px = sin(phi) * cos(theta) * rad
                val py = cos(phi) * rad * 0.78f
                val pz = sin(phi) * sin(theta) * rad
                val nl = sqrt(px * px + py * py + pz * pz).coerceAtLeast(1e-4f)
                verts.add(px); verts.add(py); verts.add(pz)
                verts.add(px / nl); verts.add(py / nl); verts.add(pz / nl)
                verts.add(u); verts.add(v)
            }
        }
        val stride = segs + 1
        for (r in 0 until rings) {
            for (s in 0 until segs) {
                val a = (r * stride + s).toShort()
                val b = ((r + 1) * stride + s).toShort()
                val c = ((r + 1) * stride + s + 1).toShort()
                val d = (r * stride + s + 1).toShort()
                inds.add(a); inds.add(d); inds.add(b)
                inds.add(b); inds.add(d); inds.add(c)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Torus mesh for glowing FPV checkpoint rings (centered in XY plane facing +Z/-Z) */
    fun buildTorus(majorR: Float = 4.9f, minorR: Float = 0.34f, majorSegs: Int = 36, minorSegs: Int = 10): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..majorSegs) {
            val u = i.toFloat() / majorSegs
            val theta = u * 2f * PI.toFloat()
            val ct = cos(theta)
            val st = sin(theta)
            for (j in 0..minorSegs) {
                val v = j.toFloat() / minorSegs
                val phi = v * 2f * PI.toFloat()
                val cp = cos(phi)
                val sp = sin(phi)
                val r = majorR + minorR * cp
                val px = r * ct
                val py = r * st
                val pz = minorR * sp
                val nx = cp * ct
                val ny = cp * st
                val nz = sp
                verts.add(px); verts.add(py); verts.add(pz)
                verts.add(nx); verts.add(ny); verts.add(nz)
                verts.add(u); verts.add(v)
            }
        }
        val stride = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Crossed translucent volumetric sunbeam shaft centered along Y = -0.5..+0.5 */
    fun buildSunRayShaft(): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        var c = 0
        for (plane in 0..1) {
            val a = plane * (PI.toFloat() * 0.5f)
            val dx = cos(a)
            val dz = sin(a)
            val nx = -dz
            val nz = dx
            val topW = 0.55f
            val botW = 1.65f
            // bottom-left, bottom-right, top-left, top-right
            verts.add(-dx * botW); verts.add(-0.5f); verts.add(-dz * botW)
            verts.add(nx); verts.add(0f); verts.add(nz); verts.add(0f); verts.add(0f)

            verts.add(dx * botW); verts.add(-0.5f); verts.add(dz * botW)
            verts.add(nx); verts.add(0f); verts.add(nz); verts.add(1f); verts.add(0f)

            verts.add(-dx * topW); verts.add(0.5f); verts.add(-dz * topW)
            verts.add(nx); verts.add(0f); verts.add(nz); verts.add(0f); verts.add(1f)

            verts.add(dx * topW); verts.add(0.5f); verts.add(dz * topW)
            verts.add(nx); verts.add(0f); verts.add(nz); verts.add(1f); verts.add(1f)

            inds.add(c.toShort()); inds.add((c + 1).toShort()); inds.add((c + 2).toShort())
            inds.add((c + 1).toShort()); inds.add((c + 3).toShort()); inds.add((c + 2).toShort())
            c += 4
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Small diamond/octahedron mote for floating golden jungle pollen */
    fun buildOctahedron(): MeshData {
        val v = floatArrayOf(
            0f, 1f, 0f, 0f, 1f, 0f, 0.5f, 1f,
            1f, 0f, 0f, 1f, 0f, 0f, 1f, 0.5f,
            0f, 0f, 1f, 0f, 0f, 1f, 0.5f, 0.5f,
            -1f, 0f, 0f, -1f, 0f, 0f, 0f, 0.5f,
            0f, 0f, -1f, 0f, 0f, -1f, 0.5f, 0.5f,
            0f, -1f, 0f, 0f, -1f, 0f, 0.5f, 0f
        )
        val i = shortArrayOf(
            0, 2, 1, 0, 3, 2, 0, 4, 3, 0, 1, 4,
            5, 1, 2, 5, 2, 3, 5, 3, 4, 5, 4, 1
        )
        return MeshData(v, i)
    }

    /** Tapered irregular fallen mossy deadwood log resting along local X axis (-0.5..+0.5) */
    fun buildFallenLog(radialSegs: Int = 8, lengthSegs: Int = 6): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (lIdx in 0..lengthSegs) {
            val v = lIdx.toFloat() / lengthSegs
            val x = v - 0.5f
            val taper = 1.0f - v * 0.28f
            val bendY = sin(v * PI.toFloat()) * 0.14f
            for (rIdx in 0..radialSegs) {
                val u = rIdx.toFloat() / radialSegs
                val theta = u * 2f * PI.toFloat()
                val lump = 1.0f + sin(theta * 3f + v * 5f) * 0.12f
                val r = taper * lump
                val py = sin(theta) * r + bendY
                val pz = cos(theta) * r
                val nl = sqrt(py * py + pz * pz).coerceAtLeast(1e-4f)
                verts.add(x); verts.add(py); verts.add(pz)
                verts.add(0.08f); verts.add(sin(theta) / nl); verts.add(cos(theta) / nl)
                verts.add(u); verts.add(v * 3f)
            }
        }
        val stride = radialSegs + 1
        for (lIdx in 0 until lengthSegs) {
            for (rIdx in 0 until radialSegs) {
                val a = (lIdx * stride + rIdx).toShort()
                val b = ((lIdx + 1) * stride + rIdx).toShort()
                val c = ((lIdx + 1) * stride + rIdx + 1).toShort()
                val d = (lIdx * stride + rIdx + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Gnarled horizontal/arched dark canopy branch bough extending along local +X (0..1) */
    fun buildBranchBough(radialSegs: Int = 6, lengthSegs: Int = 7): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (lIdx in 0..lengthSegs) {
            val v = lIdx.toFloat() / lengthSegs
            val x = v
            val taper = (1.0f - v * 0.72f).coerceAtLeast(0.18f)
            val archY = sin(v * PI.toFloat() * 0.9f) * 0.22f - v * 0.08f
            val twistZ = sin(v * 5.2f) * 0.09f
            for (rIdx in 0..radialSegs) {
                val u = rIdx.toFloat() / radialSegs
                val theta = u * 2f * PI.toFloat()
                val r = taper * (1f + sin(theta * 2f + v * 6f) * 0.12f)
                val py = sin(theta) * r + archY
                val pz = cos(theta) * r + twistZ
                verts.add(x); verts.add(py); verts.add(pz)
                verts.add(0f); verts.add(sin(theta)); verts.add(cos(theta))
                verts.add(u); verts.add(v * 3f)
            }
        }
        val stride = radialSegs + 1
        for (lIdx in 0 until lengthSegs) {
            for (rIdx in 0 until radialSegs) {
                val a = (lIdx * stride + rIdx).toShort()
                val b = ((lIdx + 1) * stride + rIdx).toShort()
                val c = ((lIdx + 1) * stride + rIdx + 1).toShort()
                val d = (lIdx * stride + rIdx + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /**
     * Sweeping multi-frond drooping cedar/pine needle tier whorl.
     * Each branch radiates outward from trunk center (0,0,0), arches gently downward,
     * and carries crisp UVs mapped to the procedural RGBA pine needle spray texture!
     */
    fun buildPineBoughTier(fronds: Int = 7): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        var cursor = 0

        for (f in 0 until fronds) {
            val baseAngle = (f.toFloat() / fronds) * 2f * PI.toFloat() + (f % 2) * 0.22f
            val dirX = cos(baseAngle)
            val dirZ = sin(baseAngle)
            val sideX = -dirZ
            val sideZ = dirX
            val len = 1.0f + (f % 3) * 0.14f
            val droop = 0.56f + (f % 2) * 0.18f
            val halfW = 0.44f + (f % 2) * 0.08f
            val elevTilt = (if (f % 2 == 0) 0.06f else -0.04f)

            val segs = 3
            for (s in 0..segs) {
                val t = s.toFloat() / segs // 0 at trunk attach, 1 at drooping outer tip
                val dist = 0.08f + t * len
                val y = elevTilt - t * t * droop + sin(t * PI.toFloat()) * 0.10f
                val w = halfW * (0.62f + t * 0.55f)
                val vUv = 1.0f - t // base at v=1, feathery tip at v=0

                // Subtle upward tilt normal for soft top-lit needle shading + V-trough cupping
                val cup = 0.07f * (1f - t * 0.35f)
                val cx = dirX * dist
                val cz = dirZ * dist

                verts.add(cx - sideX * w); verts.add(y + cup); verts.add(cz - sideZ * w)
                verts.add(-sideX * 0.22f); verts.add(0.96f); verts.add(-sideZ * 0.22f)
                verts.add(0f); verts.add(vUv)

                verts.add(cx); verts.add(y - cup * 0.5f); verts.add(cz)
                verts.add(dirX * 0.18f); verts.add(0.98f); verts.add(dirZ * 0.18f)
                verts.add(0.5f); verts.add(vUv)

                verts.add(cx + sideX * w); verts.add(y + cup); verts.add(cz + sideZ * w)
                verts.add(sideX * 0.22f); verts.add(0.96f); verts.add(sideZ * 0.22f)
                verts.add(1f); verts.add(vUv)
            }

            for (s in 0 until segs) {
                val row0 = cursor + s * 3
                val row1 = cursor + (s + 1) * 3
                // Left half strip
                inds.add(row0.toShort()); inds.add((row0 + 1).toShort()); inds.add(row1.toShort())
                inds.add((row0 + 1).toShort()); inds.add((row1 + 1).toShort()); inds.add(row1.toShort())
                // Right half strip
                inds.add((row0 + 1).toShort()); inds.add((row0 + 2).toShort()); inds.add((row1 + 1).toShort())
                inds.add((row0 + 2).toShort()); inds.add((row1 + 2).toShort()); inds.add((row1 + 1).toShort())
            }
            cursor += (segs + 1) * 3
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }

    /** Slender vertical quad streak for monsoon Storm rain particles */
    fun buildRainStreak(): MeshData {
        val v = floatArrayOf(
            -0.015f, -0.5f, 0f, 0f, 0f, 1f, 0f, 0f,
            0.015f, -0.5f, 0f, 0f, 0f, 1f, 1f, 0f,
            -0.015f, 0.5f, 0f, 0f, 0f, 1f, 0f, 1f,
            0.015f, 0.5f, 0f, 0f, 0f, 1f, 1f, 1f
        )
        val i = shortArrayOf(0, 1, 2, 1, 3, 2)
        return MeshData(v, i)
    }

    /** Full terrain mesh covering the lush basin with stream bank proximity baked in UV.x */
    fun buildTerrain(world: JungleWorld, gridX: Int = 96, gridZ: Int = 112): MeshData {
        val verts = FloatArray((gridX + 1) * (gridZ + 1) * 8)
        val inds = ShortArray(gridX * gridZ * 6)
        var vPtr = 0

        for (iz in 0..gridZ) {
            val tz = iz.toFloat() / gridZ
            val z = world.worldMinZ + tz * (world.worldMaxZ - world.worldMinZ)
            val streamX = world.streamCenterX(z)
            val hw = world.streamHalfWidth(z)

            for (ix in 0..gridX) {
                val tx = ix.toFloat() / gridX
                val x = world.worldMinX + tx * (world.worldMaxX - world.worldMinX)
                val y = world.terrainHeight(x, z)
                val n = world.terrainNormal(x, z)
                val streamProx = ((hw + 4.5f - kotlin.math.abs(x - streamX)) / (hw + 4.5f)).coerceIn(0f, 1f)

                verts[vPtr++] = x
                verts[vPtr++] = y
                verts[vPtr++] = z
                verts[vPtr++] = n.x
                verts[vPtr++] = n.y
                verts[vPtr++] = n.z
                verts[vPtr++] = streamProx
                verts[vPtr++] = y
            }
        }

        var iPtr = 0
        val stride = gridX + 1
        for (iz in 0 until gridZ) {
            for (ix in 0 until gridX) {
                val a = (iz * stride + ix).toShort()
                val b = ((iz + 1) * stride + ix).toShort()
                val c = ((iz + 1) * stride + ix + 1).toShort()
                val d = (iz * stride + ix + 1).toShort()
                inds[iPtr++] = a; inds[iPtr++] = b; inds[iPtr++] = d
                inds[iPtr++] = b; inds[iPtr++] = c; inds[iPtr++] = d
            }
        }
        return MeshData(verts, inds)
    }

    /** Winding translucent shallow stream ribbon following the valley floor */
    fun buildStreamRibbon(world: JungleWorld, lengthSegs: Int = 110, widthSegs: Int = 6): MeshData {
        val verts = FloatArray((lengthSegs + 1) * (widthSegs + 1) * 8)
        val inds = ShortArray(lengthSegs * widthSegs * 6)
        var vPtr = 0

        val zStart = world.worldMinZ + 4f
        val zEnd = world.worldMaxZ - 4f

        for (iz in 0..lengthSegs) {
            val v = iz.toFloat() / lengthSegs
            val z = zStart + v * (zEnd - zStart)
            val cx = world.streamCenterX(z)
            val hw = world.streamHalfWidth(z) + 1.8f

            for (ix in 0..widthSegs) {
                val u = ix.toFloat() / widthSegs
                val x = cx + (u * 2f - 1f) * hw
                verts[vPtr++] = x
                verts[vPtr++] = world.waterLevel
                verts[vPtr++] = z
                verts[vPtr++] = 0f
                verts[vPtr++] = 1f
                verts[vPtr++] = 0f
                verts[vPtr++] = u
                verts[vPtr++] = v * 28f
            }
        }

        var iPtr = 0
        val stride = widthSegs + 1
        for (iz in 0 until lengthSegs) {
            for (ix in 0 until widthSegs) {
                val a = (iz * stride + ix).toShort()
                val b = ((iz + 1) * stride + ix).toShort()
                val c = ((iz + 1) * stride + ix + 1).toShort()
                val d = (iz * stride + ix + 1).toShort()
                inds[iPtr++] = a; inds[iPtr++] = b; inds[iPtr++] = d
                inds[iPtr++] = b; inds[iPtr++] = c; inds[iPtr++] = d
            }
        }
        return MeshData(verts, inds)
    }

    /** Sky dome hemisphere */
    fun buildSkyDome(rings: Int = 14, segs: Int = 24, radius: Float = 320f): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (r in 0..rings) {
            val v = r.toFloat() / rings
            val phi = v * (PI.toFloat() * 0.56f) // extend slightly below horizon
            val sp = sin(phi)
            val cp = cos(phi)
            for (s in 0..segs) {
                val u = s.toFloat() / segs
                val theta = u * 2f * PI.toFloat()
                val x = sp * cos(theta) * radius
                val y = cp * radius
                val z = sp * sin(theta) * radius
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(-x / radius); verts.add(-y / radius); verts.add(-z / radius)
                verts.add(u); verts.add(v)
            }
        }
        val stride = segs + 1
        for (r in 0 until rings) {
            for (s in 0 until segs) {
                val a = (r * stride + s).toShort()
                val b = ((r + 1) * stride + s).toShort()
                val c = ((r + 1) * stride + s + 1).toShort()
                val d = (r * stride + s + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toShortArray())
    }
}
