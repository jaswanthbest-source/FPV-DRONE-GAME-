package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Old-growth Pacific/Western-Ghats cedar & pine cathedral forest generator matching Photos 2 & 3:
 * - Towering dark furrowed cedar and pine trunks rising from wide flared mossy buttress roots
 * - Stark crooked bare deadwood lower limbs projecting cleanly beneath living crowns
 * - Multi-tiered sweeping drooping pine-needle bough whorls (alpha-cutout feathery needle texture!)
 * - Balanced winding sunlit dirt trail & glistening shallow stream framed closely by trunks
 * - Fallen mossy logs, velvety moss-capped boulders, dense undergrowth ferns, 48 sunbeams & Storm rain
 */
class JungleWorld(seed: Long = 19470815L) {

    val waterLevel = 0.0f
    val worldMinX = -135f
    val worldMaxX = 135f
    val worldMinZ = -245f
    val worldMaxZ = 115f

    /** Directional sunlight slanting sharply through the narrow cathedral canopy corridor */
    val sunDirection = Vec3(0.40f, 0.78f, -0.48f).normalized()

    val rings: List<CheckpointRing>
    val cylinderColliders = ArrayList<CylinderCollider>(700)
    val sphereColliders = ArrayList<SphereCollider>(200)
    val coursePathSamples = ArrayList<Vec3>(220)

    val cedarTrunks: InstanceBufferData
    val pineBoughs: InstanceBufferData
    val bareLimbs: InstanceBufferData
    val heroButtressRoots: InstanceBufferData
    val fallenLogs: InstanceBufferData
    val ferns: InstanceBufferData
    val rocks: InstanceBufferData
    val vines: InstanceBufferData
    val sunRays: InstanceBufferData
    val pollenMotes: InstanceBufferData
    val rainStreaks: InstanceBufferData

    val startSpawnPos: Vec3
    val startSpawnYaw: Float

    init {
        val rng = Random(seed)

        rings = buildCourseRings()
        buildCourseSamples()

        val firstRing = rings.first()
        startSpawnPos = firstRing.spawnPos
        startSpawnYaw = firstRing.spawnYaw

        val trunkList = ArrayList<Float>(340 * 20)
        val boughTierList = ArrayList<Float>(1850 * 20)
        val bareLimbList = ArrayList<Float>(680 * 20)
        val rootList = ArrayList<Float>(160 * 20)
        val logList = ArrayList<Float>(80 * 20)
        val fernList = ArrayList<Float>(620 * 20)
        val rockList = ArrayList<Float>(190 * 20)
        val vineList = ArrayList<Float>(140 * 20)
        val rayList = ArrayList<Float>(52 * 20)
        val pollenList = ArrayList<Float>(240 * 20)
        val rainList = ArrayList<Float>(420 * 20)

        val mh = Mat4Helper()
        val m = FloatArray(16)

        fun pushInstance(
            list: ArrayList<Float>,
            px: Float, py: Float, pz: Float,
            rx: Float, ry: Float, rz: Float,
            sx: Float, sy: Float, sz: Float,
            r: Float, g: Float, b: Float, a: Float = 1f
        ) {
            mh.setTransform(m, 0, px, py, pz, rx, ry, rz, sx, sy, sz)
            for (i in 0 until 16) list.add(m[i])
            list.add(r); list.add(g); list.add(b); list.add(a)
        }

        // 1. Place towering OLD-GROWTH CEDAR & PINE CATHEDRAL TREES framing the winding trail
        val treeTarget = 315
        var placed = 0
        var attempts = 0
        while (placed < treeTarget && attempts < 7200) {
            attempts++
            // First 125 trees frame the winding forest trail closely for thrilling depth & parallax!
            val isHeroTrailTree = placed < 125
            val x: Float
            val z: Float
            if (isHeroTrailTree) {
                val sample = coursePathSamples[rng.nextInt(coursePathSamples.size)]
                val side = if (rng.nextBoolean()) 1f else -1f
                val offset = 7.4f + rng.nextFloat() * 10.5f
                val jitter = (rng.nextFloat() - 0.5f) * 6.5f
                x = sample.x + side * offset
                z = sample.z + jitter
            } else {
                x = rng.nextFloat() * 240f - 120f
                z = rng.nextFloat() * 340f - 235f
            }

            if (x < worldMinX + 5f || x > worldMaxX - 5f || z < worldMinZ + 5f || z > worldMaxZ - 5f) continue
            val sd = abs(x - streamCenterX(z))
            if (sd < 5.6f) continue // Keep shallow glistening stream clear
            if (minDistToCourse(x, z, 7.2f) < 7.2f) continue // Balanced winding corridor
            if (minDistToRings(x, z) < 8.6f) continue
            if (hasNearbyTrunk(x, z, 5.1f)) continue

            val groundY = terrainHeight(x, z)
            val isColossal = isHeroTrailTree && rng.nextFloat() < 0.34f
            val height = if (isColossal) 29f + rng.nextFloat() * 12f else 22f + rng.nextFloat() * 14f
            val baseRadius = (if (isColossal) 0.92f else 0.52f) + (height / 40f) * 0.42f + rng.nextFloat() * 0.16f
            val tiltX = rng.nextFloat() * 3.0f - 1.5f
            val tiltZ = rng.nextFloat() * 3.0f - 1.5f
            val barkShade = 0.44f + rng.nextFloat() * 0.32f

            pushInstance(
                trunkList,
                x, groundY - 0.65f, z,
                tiltX, rng.nextFloat() * 360f, tiltZ,
                baseRadius, height, baseRadius,
                0.28f * barkShade, 0.23f * barkShade, 0.18f * barkShade
            )
            cylinderColliders.add(
                CylinderCollider(
                    x = x, z = z,
                    baseY = groundY - 1f,
                    topY = groundY + height * 0.96f,
                    radius = baseRadius * 0.92f,
                    label = "CEDAR TRUNK"
                )
            )

            // Massive mossy flared buttress root ribs gripping the soil on hero trail cedars (Photo 2!)
            if (isColossal) {
                val rCount = 3 + rng.nextInt(3)
                for (rt in 0 until rCount) {
                    val rYaw = (rt.toFloat() / rCount) * 360f + rng.nextFloat() * 38f
                    val rad = Math.toRadians(rYaw.toDouble()).toFloat()
                    val rOff = baseRadius * 0.85f
                    pushInstance(
                        rootList,
                        x + cos(rad) * rOff,
                        groundY - 0.15f,
                        z - sin(rad) * rOff,
                        0f, rYaw, -24f - rng.nextFloat() * 12f,
                        baseRadius * 2.2f, baseRadius * 0.68f, baseRadius * 0.42f,
                        0.26f * barkShade, 0.24f * barkShade, 0.16f * barkShade
                    )
                }
            }

            // Signature bare DEAD / LOWER LIMBS jutting crookedly out of dark lower trunks (Photos 2 & 3!)
            val bareCount = if (isHeroTrailTree) (2 + rng.nextInt(3)) else (1 + if (rng.nextFloat() > 0.4f) 1 else 0)
            for (bl in 0 until bareCount) {
                val limbFrac = 0.26f + (bl.toFloat() / bareCount) * 0.30f + rng.nextFloat() * 0.05f
                val bY = groundY + height * limbFrac
                val bYaw = rng.nextFloat() * 360f
                val bLen = 2.8f + rng.nextFloat() * 3.8f
                val bThick = (0.09f + rng.nextFloat() * 0.11f) * (1.15f - limbFrac * 0.45f)
                // Slightly drooping crooked silhouette protruding from the trunk center
                pushInstance(
                    bareLimbList,
                    x, bY, z,
                    rng.nextFloat() * 8f - 4f, bYaw, -12f + rng.nextFloat() * 14f,
                    bLen, bThick, bThick,
                    0.20f * barkShade, 0.18f * barkShade, 0.15f * barkShade
                )
            }

            // Ultra-detailed drooping LAYERED PINE NEEDLE BOUGH WHORLS (alpha-cutout pine sprays!)
            val tierCount = if (isColossal) 6 else 5
            val crownStart = 0.46f + rng.nextFloat() * 0.12f
            val crownSpan = 0.50f
            for (ti in 0 until tierCount) {
                val tt = ti.toFloat() / (tierCount - 1).coerceAtLeast(1)
                val tierY = groundY + height * (crownStart + tt * crownSpan)
                // Conical cedar/pine taper: wide drooping lower skirts narrowing sharply to the crown peak
                val widthFactor = (1.0f - tt * 0.68f).coerceAtLeast(0.28f)
                val tierRadius = (5.4f + rng.nextFloat() * 2.2f) * widthFactor * (if (isColossal) 1.18f else 0.96f)
                val tierHeight = 2.4f + widthFactor * 2.1f
                val tone = rng.nextFloat()
                // Deep evergreen shadow under-tiers transitioning to vibrant sunlit pine tips near the top!
                val tintR = 0.48f + tt * 0.36f + tone * 0.12f
                val tintG = 0.66f + tt * 0.34f + tone * 0.10f
                val tintB = 0.46f + tt * 0.24f
                pushInstance(
                    boughTierList,
                    x, tierY, z,
                    rng.nextFloat() * 5f - 2.5f, rng.nextFloat() * 360f, rng.nextFloat() * 5f - 2.5f,
                    tierRadius, tierHeight, tierRadius * (0.94f + rng.nextFloat() * 0.12f),
                    tintR, tintG, tintB
                )
            }

            // Subtle sparse hanging moss wisps/vines under hero trail limbs
            if (isHeroTrailTree && rng.nextFloat() < 0.38f) {
                val a = rng.nextFloat() * (2f * PI.toFloat())
                val d = 1.6f + rng.nextFloat() * 2.4f
                pushInstance(
                    vineList,
                    x + cos(a) * d, groundY + height * 0.58f, z + sin(a) * d,
                    0f, rng.nextFloat() * 360f, 0f,
                    0.22f + rng.nextFloat() * 0.12f, 4.2f + rng.nextFloat() * 4.5f, 0.22f + rng.nextFloat() * 0.12f,
                    0.18f, 0.38f, 0.16f
                )
            }
            placed++
        }

        // 2. FALLEN MOSSY LOGS resting across banks, mounds & near the dirt trail (Photo 2!)
        var logsPlaced = 0
        attempts = 0
        while (logsPlaced < 72 && attempts < 1400) {
            attempts++
            val nearTrail = logsPlaced < 46
            val z = rng.nextFloat() * 290f - 210f
            val x = if (nearTrail) {
                val side = if (rng.nextBoolean()) 1f else -1f
                streamCenterX(z) + side * (5.2f + rng.nextFloat() * 12.0f)
            } else {
                rng.nextFloat() * 200f - 100f
            }
            val groundY = terrainHeight(x, z)
            if (groundY < waterLevel + 0.12f) continue
            if (minDistToRings(x, z) < 5.5f) continue

            val length = 4.2f + rng.nextFloat() * 4.8f
            val thick = 0.28f + rng.nextFloat() * 0.36f
            val shade = 0.50f + rng.nextFloat() * 0.28f

            pushInstance(
                logList,
                x, groundY + thick * 0.40f, z,
                rng.nextFloat() * 8f - 4f, rng.nextFloat() * 360f, rng.nextFloat() * 14f - 7f,
                length, thick, thick,
                0.28f * shade, 0.23f * shade, 0.16f * shade
            )
            logsPlaced++
        }

        // 3. Lush dense FERN undergrowth carpeting damp banks, roots & fallen logs
        var fernsPlaced = 0
        attempts = 0
        while (fernsPlaced < 600 && attempts < 2200) {
            attempts++
            val z = rng.nextFloat() * 305f - 220f
            val x = if (fernsPlaced < 300) {
                val side = if (rng.nextBoolean()) 1f else -1f
                streamCenterX(z) + side * (4.1f + rng.nextFloat() * 12.5f)
            } else {
                rng.nextFloat() * 210f - 105f
            }
            val groundY = terrainHeight(x, z)
            if (groundY < waterLevel + 0.06f) continue

            val scale = 0.95f + rng.nextFloat() * 1.65f
            val fTone = rng.nextFloat()
            pushInstance(
                fernList,
                x, groundY - 0.10f, z,
                rng.nextFloat() * 9f - 4.5f, rng.nextFloat() * 360f, rng.nextFloat() * 9f - 4.5f,
                scale, scale * (0.82f + rng.nextFloat() * 0.42f), scale,
                0.10f + fTone * 0.14f, 0.34f + fTone * 0.24f, 0.08f + fTone * 0.07f
            )
            fernsPlaced++
        }

        // 4. Velvety MOSS-CAPPED BOULDERS lining trail bends & shallow wet stream bed
        var rocksPlaced = 0
        attempts = 0
        while (rocksPlaced < 175 && attempts < 1400) {
            attempts++
            val z = rng.nextFloat() * 300f - 215f
            val inStream = rocksPlaced < 92
            val x = if (inStream) {
                streamCenterX(z) + (rng.nextFloat() - 0.5f) * 10.2f
            } else {
                val side = if (rng.nextBoolean()) 1f else -1f
                streamCenterX(z) + side * (5.2f + rng.nextFloat() * 36f)
            }
            if (minDistToRings(x, z) < 5.0f) continue

            val groundY = terrainHeight(x, z)
            val rx = if (inStream) 0.55f + rng.nextFloat() * 1.15f else 1.0f + rng.nextFloat() * 2.15f
            val ry = rx * (0.48f + rng.nextFloat() * 0.38f)
            val rz = rx * (0.76f + rng.nextFloat() * 0.46f)
            val shade = 0.52f + rng.nextFloat() * 0.30f

            pushInstance(
                rockList,
                x, groundY + ry * 0.24f - 0.18f, z,
                rng.nextFloat() * 18f - 9f, rng.nextFloat() * 360f, rng.nextFloat() * 18f - 9f,
                rx, ry, rz,
                0.20f * shade, 0.23f * shade, 0.20f * shade
            )
            if (max(rx, rz) > 1.25f && minDistToCourse(x, z, 5.4f) > 5.2f) {
                sphereColliders.add(
                    SphereCollider(Vec3(x, groundY + ry * 0.45f, z), max(rx, rz) * 0.72f, "MOSSY BOULDER")
                )
            }
            rocksPlaced++
        }

        // 5. Razor-sharp CREPUSCULAR SUNBEAMS (god rays slanting through tall pine gaps — Photo 3!)
        val sunAlignYaw = Math.toDegrees(atan2(sunDirection.x.toDouble(), sunDirection.z.toDouble())).toFloat()
        val sunTilt = Math.toDegrees(
            atan2(
                sqrt((sunDirection.x * sunDirection.x + sunDirection.z * sunDirection.z).toDouble()),
                sunDirection.y.toDouble()
            )
        ).toFloat()

        for (i in 0 until 48) {
            val anchor = if (i < 32) {
                val r = rings[i % rings.size]
                Vec3(
                    r.center.x + (rng.nextFloat() - 0.5f) * 24f,
                    terrainHeight(r.center.x, r.center.z),
                    r.center.z + (rng.nextFloat() - 0.5f) * 24f
                )
            } else {
                val z = rng.nextFloat() * 240f - 190f
                val x = streamCenterX(z) + (rng.nextFloat() - 0.5f) * 26f
                Vec3(x, terrainHeight(x, z), z)
            }
            val shaftH = 34f + rng.nextFloat() * 16f
            val shaftW = 1.9f + rng.nextFloat() * 3.1f
            val alpha = 0.095f + rng.nextFloat() * 0.08f
            pushInstance(
                rayList,
                anchor.x + sunDirection.x * (shaftH * 0.34f),
                anchor.y + shaftH * 0.42f,
                anchor.z + sunDirection.z * (shaftH * 0.34f),
                sunTilt * 0.90f,
                sunAlignYaw + (rng.nextFloat() - 0.5f) * 14f,
                0f,
                shaftW, shaftH, shaftW,
                1.0f, 1.0f, 1.0f, alpha // tinted dynamically by active Morning / Mist / Storm mood shader!
            )
        }

        // 6. Floating sunlit dust & mist droplets
        for (i in 0 until 230) {
            val z = rng.nextFloat() * 290f - 210f
            val x = streamCenterX(z) + (rng.nextFloat() - 0.5f) * 75f
            val groundY = terrainHeight(x, z)
            val y = max(waterLevel + 0.5f, groundY + 0.6f + rng.nextFloat() * 14f)
            val sz = 0.08f + rng.nextFloat() * 0.13f
            pushInstance(
                pollenList,
                x, y, z,
                0f, 0f, 0f,
                sz, sz, sz,
                0.95f, 0.98f, 0.88f, 0.42f + rng.nextFloat() * 0.42f
            )
        }

        // 7. Rain streaks (instanced local box around camera, animated in shader during STORM mood!)
        for (i in 0 until 400) {
            val rx = (rng.nextFloat() - 0.5f) * 44f
            val ry = rng.nextFloat() * 26f
            val rz = (rng.nextFloat() - 0.5f) * 44f
            val len = 0.9f + rng.nextFloat() * 0.9f
            pushInstance(
                rainList,
                rx, ry, rz,
                0f, 0f, 8f,
                1.0f, len, 1.0f,
                0.76f, 0.86f, 0.95f, 0.36f + rng.nextFloat() * 0.30f
            )
        }

        cedarTrunks = InstanceBufferData(trunkList.size / 20, trunkList.toFloatArray())
        pineBoughs = InstanceBufferData(boughTierList.size / 20, boughTierList.toFloatArray())
        bareLimbs = InstanceBufferData(bareLimbList.size / 20, bareLimbList.toFloatArray())
        heroButtressRoots = InstanceBufferData(rootList.size / 20, rootList.toFloatArray())
        fallenLogs = InstanceBufferData(logList.size / 20, logList.toFloatArray())
        ferns = InstanceBufferData(fernList.size / 20, fernList.toFloatArray())
        rocks = InstanceBufferData(rockList.size / 20, rockList.toFloatArray())
        vines = InstanceBufferData(vineList.size / 20, vineList.toFloatArray())
        sunRays = InstanceBufferData(rayList.size / 20, rayList.toFloatArray())
        pollenMotes = InstanceBufferData(pollenList.size / 20, pollenList.toFloatArray())
        rainStreaks = InstanceBufferData(rainList.size / 20, rainList.toFloatArray())
    }

    fun streamCenterX(z: Float): Float {
        return sin(z * 0.022f) * 19.0f + sin(z * 0.053f + 1.2f) * 6.5f
    }

    fun streamHalfWidth(z: Float): Float {
        return 4.8f + sin(z * 0.041f + 0.5f) * 1.15f
    }

    fun terrainHeight(x: Float, z: Float): Float {
        val sx = streamCenterX(z)
        val distToStream = abs(x - sx)
        val hw = streamHalfWidth(z)

        val hills = sin(x * 0.045f + 0.7f) * cos(z * 0.038f - 0.3f) * 2.5f +
            sin(x * 0.11f - z * 0.09f) * 0.90f +
            cos(x * 0.21f + z * 0.17f) * 0.34f

        val edgeDistX = max(0f, abs(x) - 62f) / 70f
        val edgeDistZ = max(0f, max(z - 68f, -195f - z)) / 60f
        val valleyWall = (edgeDistX * edgeDistX * 30f) + (edgeDistZ * edgeDistZ * 26f)

        val baseSlope = 1.6f + hills + valleyWall

        val bankWidth = hw + 6.8f
        return if (distToStream < bankWidth) {
            val t = distToStream / bankWidth
            val smooth = t * t * (3f - 2f * t)
            (-0.78f) * (1f - smooth) + baseSlope * smooth
        } else {
            baseSlope
        }
    }

    fun terrainNormal(x: Float, z: Float): Vec3 {
        val eps = 0.6f
        val hL = terrainHeight(x - eps, z)
        val hR = terrainHeight(x + eps, z)
        val hD = terrainHeight(x, z - eps)
        val hU = terrainHeight(x, z + eps)
        return Vec3(hL - hR, 2f * eps, hD - hU).normalized()
    }

    private fun buildCourseRings(): List<CheckpointRing> {
        val rawPts = listOf(
            Vec3(streamCenterX(36f) - 2f, 4.4f, 36f),
            Vec3(streamCenterX(4f) + 1.5f, 3.3f, 4f),
            Vec3(streamCenterX(-28f) - 10f, 5.2f, -28f),
            Vec3(streamCenterX(-62f) + 14f, 8.6f, -62f),
            Vec3(streamCenterX(-96f) + 2f, 4.0f, -96f),
            Vec3(streamCenterX(-128f) - 18f, 6.2f, -128f),
            Vec3(streamCenterX(-158f) + 10f, 7.8f, -158f),
            Vec3(streamCenterX(-184f) - 6f, 4.8f, -184f),
            Vec3(streamCenterX(-146f) + 26f, 6.4f, -146f),
            Vec3(streamCenterX(-102f) + 24f, 5.0f, -102f)
        )

        val safeCenters = rawPts.map { p ->
            val minSafeY = max(waterLevel + 2.8f, terrainHeight(p.x, p.z) + 3.4f)
            Vec3(p.x, max(p.y, minSafeY), p.z)
        }

        return safeCenters.mapIndexed { idx, c ->
            val prev = if (idx == 0) Vec3(c.x + 2f, c.y, c.z + 28f) else safeCenters[idx - 1]
            val next = if (idx == safeCenters.lastIndex) c + (c - prev) else safeCenters[idx + 1]
            val forward = (next - prev).let { Vec3(it.x, it.y * 0.25f, it.z) }.normalized()

            val spawnAnchor = if (idx == 0) {
                Vec3(c.x + 1f, max(terrainHeight(c.x + 1f, c.z + 24f) + 3.8f, 5.0f), c.z + 24f)
            } else {
                val backDir = (prev - c).let { Vec3(it.x, 0f, it.z) }.normalized()
                val sp = c + backDir * 14f
                Vec3(sp.x, max(terrainHeight(sp.x, sp.z) + 3.6f, c.y), sp.z)
            }
            val spawnFwd = (c - spawnAnchor).let { Vec3(it.x, 0f, it.z) }.normalized()
            val spawnYaw = atan2(-spawnFwd.x, -spawnFwd.z)

            CheckpointRing(
                index = idx,
                center = c,
                normal = forward,
                radius = 4.9f,
                spawnPos = spawnAnchor,
                spawnYaw = spawnYaw
            )
        }
    }

    private fun buildCourseSamples() {
        coursePathSamples.clear()
        val startPt = rings.first().spawnPos
        val pts = listOf(startPt) + rings.map { it.center }
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val steps = 14
            for (s in 0..steps) {
                val t = s.toFloat() / steps
                coursePathSamples.add(a * (1f - t) + b * t)
            }
        }
    }

    private fun minDistToCourse(x: Float, z: Float, earlyExit: Float): Float {
        var bestSq = Float.MAX_VALUE
        val exitSq = earlyExit * earlyExit
        for (i in 0 until coursePathSamples.size) {
            val p = coursePathSamples[i]
            val dx = x - p.x
            val dz = z - p.z
            val dSq = dx * dx + dz * dz
            if (dSq < bestSq) {
                bestSq = dSq
                if (bestSq < exitSq) return sqrt(bestSq)
            }
        }
        return sqrt(bestSq)
    }

    private fun minDistToRings(x: Float, z: Float): Float {
        var bestSq = Float.MAX_VALUE
        for (r in rings) {
            val dx = x - r.center.x
            val dz = z - r.center.z
            val dSq = dx * dx + dz * dz
            if (dSq < bestSq) bestSq = dSq
        }
        return sqrt(bestSq)
    }

    private fun hasNearbyTrunk(x: Float, z: Float, minSpacing: Float): Boolean {
        val mSq = minSpacing * minSpacing
        for (i in 0 until cylinderColliders.size) {
            val c = cylinderColliders[i]
            val dx = x - c.x
            val dz = z - c.z
            if (dx * dx + dz * dz < mSq) return true
        }
        return false
    }
}
