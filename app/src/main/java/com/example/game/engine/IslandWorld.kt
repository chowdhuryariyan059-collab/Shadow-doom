package com.example.game.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class BuildingKind {
    CONCRETE_HOUSE, CONTAINER_RED, CONTAINER_BLUE, WATCHTOWER, COVER_WALL, RUIN_PILLAR
}

data class WorldBox(
    val x: Float,
    val y: Float, // bottom ground y
    val z: Float,
    val halfW: Float,
    val height: Float,
    val halfD: Float,
    val kind: BuildingKind,
    val colorR: Float,
    val colorG: Float,
    val colorB: Float
)

data class WorldTree(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val isPine: Boolean
)

data class WorldRock(
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float,
    val height: Float
)

data class ShieldWallEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    var hp: Float = 260f,
    var ttlSec: Float = 22f
)

data class AirdropCrate(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    var opened: Boolean = false
)

/**
 * Massive procedural coastal island battleground (~540x540 playable diameter)
 * with hills, concrete compounds, harbor containers, watchtowers, cover walls,
 * trees, boulders, and deterministic collision queries.
 */
class IslandWorld(seed: Int = 2026) {
    val islandRadius = 260f
    val boxes = ArrayList<WorldBox>()
    val trees = ArrayList<WorldTree>()
    val rocks = ArrayList<WorldRock>()
    val airdrops = ArrayList<AirdropCrate>()
    val shieldWalls = ArrayList<ShieldWallEntity>()

    init {
        val rng = Random(seed)
        buildCentralCitadel(rng)
        buildCompound(x = -85f, z = -70f, rng = rng, label = 0)
        buildCompound(x = 92f, z = -64f, rng = rng, label = 1)
        buildCompound(x = -78f, z = 88f, rng = rng, label = 2)
        buildCompound(x = 86f, z = 82f, rng = rng, label = 3)
        buildHarborContainers(x = 0f, z = -148f)
        buildHarborContainers(x = -146f, z = 6f)
        buildHarborContainers(x = 148f, z = 12f)

        // Scatter tactical cover walls along roads
        for (i in 0 until 26) {
            val angle = i * (2f * Math.PI.toFloat() / 26f) + rng.nextFloat() * 0.14f
            val dist = 36f + rng.nextFloat() * 145f
            val cx = cos(angle) * dist
            val cz = sin(angle) * dist
            val gy = terrainHeight(cx, cz)
            if (gy > 0.8f && !isInsideBox(cx, cz, 5f)) {
                val wideX = rng.nextBoolean()
                boxes.add(
                    WorldBox(
                        x = cx,
                        y = gy - 0.3f,
                        z = cz,
                        halfW = if (wideX) 3.4f else 0.9f,
                        height = 2.1f,
                        halfD = if (wideX) 0.9f else 3.4f,
                        kind = BuildingKind.COVER_WALL,
                        colorR = 0.42f,
                        colorG = 0.44f,
                        colorB = 0.47f
                    )
                )
            }
        }

        // Trees (pines on hills, palms near coast)
        var attempts = 0
        while (trees.size < 115 && attempts < 550) {
            attempts++
            val a = rng.nextFloat() * 6.28318f
            val r = 24f + sqrt(rng.nextFloat()) * (islandRadius - 32f)
            val tx = cos(a) * r
            val tz = sin(a) * r
            val ty = terrainHeight(tx, tz)
            if (ty < 0.7f) continue
            if (isInsideBox(tx, tz, 6.2f)) continue
            val isPine = r < 165f || rng.nextFloat() < 0.55f
            trees.add(WorldTree(tx, ty - 0.25f, tz, 0.85f + rng.nextFloat() * 0.65f, isPine))
        }

        // Boulders
        for (i in 0 until 44) {
            val a = rng.nextFloat() * 6.28318f
            val r = 30f + sqrt(rng.nextFloat()) * (islandRadius - 38f)
            val rx = cos(a) * r
            val rz = sin(a) * r
            val ry = terrainHeight(rx, rz)
            if (ry < 0.3f || isInsideBox(rx, rz, 6f)) continue
            val rad = 1.6f + rng.nextFloat() * 2.2f
            rocks.add(WorldRock(rx, ry - 0.4f, rz, rad, rad * (0.9f + rng.nextFloat() * 0.6f)))
        }

        // Initial Airdrop crates at strategic high-value landmarks
        val dropCoords = listOf(
            0f to 0f,
            -95f to -80f,
            98f to -55f,
            -70f to 96f,
            84f to 94f,
            0f to -130f
        )
        dropCoords.forEachIndexed { idx, (dx, dz) ->
            airdrops.add(AirdropCrate(idx + 1, dx, terrainHeight(dx, dz), dz, opened = false))
        }
    }

    private fun buildCentralCitadel(rng: Random) {
        val ring = 22f
        for (i in 0 until 4) {
            val a = i * (Math.PI.toFloat() / 2f) + 0.785f
            val bx = cos(a) * ring
            val bz = sin(a) * ring
            boxes.add(
                WorldBox(
                    x = bx,
                    y = terrainHeight(bx, bz) - 0.8f,
                    z = bz,
                    halfW = 4.6f,
                    height = 8.2f + rng.nextFloat() * 2.5f,
                    halfD = 4.6f,
                    kind = BuildingKind.WATCHTOWER,
                    colorR = 0.35f,
                    colorG = 0.36f,
                    colorB = 0.40f
                )
            )
        }
        // Corner ruin pillars around center plaza
        for (i in 0 until 8) {
            val a = i * (Math.PI.toFloat() / 4f)
            val px = cos(a) * 12f
            val pz = sin(a) * 12f
            boxes.add(
                WorldBox(
                    x = px,
                    y = terrainHeight(px, pz) - 0.4f,
                    z = pz,
                    halfW = 1.4f,
                    height = 3.2f,
                    halfD = 1.4f,
                    kind = BuildingKind.RUIN_PILLAR,
                    colorR = 0.48f,
                    colorG = 0.45f,
                    colorB = 0.42f
                )
            )
        }
    }

    private fun buildCompound(x: Float, z: Float, rng: Random, label: Int) {
        val offsets = listOf(-12f to -9f, 12f to -8f, -10f to 11f, 11f to 10f)
        offsets.forEachIndexed { idx, (ox, oz) ->
            val bx = x + ox
            val bz = z + oz
            val gy = terrainHeight(bx, bz)
            val isContainer = (idx + label) % 3 == 0
            if (isContainer) {
                val red = (idx + label) % 2 == 0
                boxes.add(
                    WorldBox(
                        x = bx,
                        y = gy - 0.4f,
                        z = bz,
                        halfW = if (red) 5.5f else 2.6f,
                        height = 3.5f,
                        halfD = if (red) 2.6f else 5.5f,
                        kind = if (red) BuildingKind.CONTAINER_RED else BuildingKind.CONTAINER_BLUE,
                        colorR = if (red) 0.68f else 0.16f,
                        colorG = if (red) 0.22f else 0.40f,
                        colorB = if (red) 0.20f else 0.60f
                    )
                )
            } else {
                boxes.add(
                    WorldBox(
                        x = bx,
                        y = gy - 0.8f,
                        z = bz,
                        halfW = 5.4f + rng.nextFloat() * 1.4f,
                        height = 5.2f + rng.nextFloat() * 2.2f,
                        halfD = 4.6f + rng.nextFloat() * 1.2f,
                        kind = BuildingKind.CONCRETE_HOUSE,
                        colorR = 0.56f + rng.nextFloat() * 0.08f,
                        colorG = 0.52f + rng.nextFloat() * 0.06f,
                        colorB = 0.46f + rng.nextFloat() * 0.05f
                    )
                )
            }
        }
    }

    private fun buildHarborContainers(x: Float, z: Float) {
        val slots = listOf(-14f to 0f, 0f to 6f, 14f to -4f)
        slots.forEachIndexed { i, (ox, oz) ->
            val bx = x + ox
            val bz = z + oz
            val red = i % 2 == 0
            boxes.add(
                WorldBox(
                    x = bx,
                    y = terrainHeight(bx, bz) - 0.5f,
                    z = bz,
                    halfW = 5.6f,
                    height = 3.4f,
                    halfD = 2.6f,
                    kind = if (red) BuildingKind.CONTAINER_RED else BuildingKind.CONTAINER_BLUE,
                    colorR = if (red) 0.72f else 0.15f,
                    colorG = if (red) 0.24f else 0.44f,
                    colorB = if (red) 0.19f else 0.65f
                )
            )
        }
    }

    /**
     * Smooth rolling coastal island elevation heightmap.
     */
    fun terrainHeight(x: Float, z: Float): Float {
        val dist = sqrt(x * x + z * z)
        val norm = dist / islandRadius
        if (norm > 1.22f) return -2.2f
        val islandMask = ((1.06f - norm) / 0.26f).coerceIn(0f, 1f)
        val smoothMask = islandMask * islandMask * (3f - 2f * islandMask)
        val baseHills =
            sin(x * 0.022f) * cos(z * 0.021f) * 5.2f +
                sin(x * 0.052f + 1.1f) * sin(z * 0.048f) * 2.4f +
                cos((x + z) * 0.015f) * 2.8f
        val centralPlateau = if (dist < 48f) {
            val t = 1f - dist / 48f
            t * t * 5.6f
        } else 0f
        val raw = (3.8f + baseHills * 0.65f + centralPlateau)
        return -2.2f + (raw + 2.2f) * smoothMask
    }

    fun isInsideBox(x: Float, z: Float, pad: Float): Boolean {
        for (i in boxes.indices) {
            val b = boxes[i]
            if (abs(x - b.x) < b.halfW + pad && abs(z - b.z) < b.halfD + pad) return true
        }
        return false
    }

    /**
     * Resolves horizontal circle-vs-AABB collision with solid buildings, rocks, and energy shields.
     * Returns adjusted (x, z) pair using caller-provided float array to avoid allocations.
     */
    fun resolveCollision(x: Float, z: Float, y: Float, radius: Float, outXZ: FloatArray) {
        var rx = x
        var rz = z

        // Clamp inside outer ocean swim boundary
        val dist = sqrt(rx * rx + rz * rz)
        val maxR = islandRadius + 6f
        if (dist > maxR && dist > 0.001f) {
            rx = rx / dist * maxR
            rz = rz / dist * maxR
        }

        for (i in boxes.indices) {
            val b = boxes[i]
            if (y > b.y + b.height + 0.2f) continue
            val closestX = rx.coerceIn(b.x - b.halfW, b.x + b.halfW)
            val closestZ = rz.coerceIn(b.z - b.halfD, b.z + b.halfD)
            val dx = rx - closestX
            val dz = rz - closestZ
            val d2 = dx * dx + dz * dz
            if (d2 < radius * radius) {
                if (d2 > 0.0001f) {
                    val d = sqrt(d2)
                    val push = radius - d
                    rx += (dx / d) * push
                    rz += (dz / d) * push
                } else {
                    // Inside box center: eject along nearest face
                    val overlapX = (b.halfW + radius) - abs(rx - b.x)
                    val overlapZ = (b.halfD + radius) - abs(rz - b.z)
                    if (overlapX < overlapZ) {
                        rx += if (rx >= b.x) overlapX else -overlapX
                    } else {
                        rz += if (rz >= b.z) overlapZ else -overlapZ
                    }
                }
            }
        }

        for (i in rocks.indices) {
            val r = rocks[i]
            val dx = rx - r.x
            val dz = rz - r.z
            val minD = radius + r.radius * 0.85f
            val d2 = dx * dx + dz * dz
            if (d2 < minD * minD && d2 > 0.0001f) {
                val d = sqrt(d2)
                val push = minD - d
                rx += (dx / d) * push
                rz += (dz / d) * push
            }
        }

        for (i in shieldWalls.indices) {
            val sw = shieldWalls[i]
            val dx = rx - sw.x
            val dz = rz - sw.z
            val minD = radius + 1.8f
            val d2 = dx * dx + dz * dz
            if (d2 < minD * minD && d2 > 0.0001f) {
                val nx = -sin(sw.yawRad)
                val nz = -cos(sw.yawRad)
                val side = dx * nx + dz * nz
                val along = dx * (-nz) + dz * nx
                if (abs(along) < 2.8f && abs(side) < radius + 0.55f) {
                    val sign = if (side >= 0f) 1f else -1f
                    val push = (radius + 0.55f) - abs(side)
                    rx += nx * sign * push
                    rz += nz * sign * push
                }
            }
        }

        outXZ[0] = rx
        outXZ[1] = rz
    }

    /**
     * Fast ray-vs-AABB hit check returning hit distance `t` along normalized ray, or Float.MAX_VALUE.
     */
    fun raycastBuildings(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        var bestT = maxDist
        for (i in boxes.indices) {
            val b = boxes[i]
            val t = rayAabb(
                ox, oy, oz, dx, dy, dz,
                b.x - b.halfW, b.y, b.z - b.halfD,
                b.x + b.halfW, b.y + b.height, b.z + b.halfD
            )
            if (t in 0.01f..bestT) bestT = t
        }
        return bestT
    }

    private fun rayAabb(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float
    ): Float {
        var tMin = 0f
        var tMax = Float.MAX_VALUE

        if (abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return Float.MAX_VALUE
        } else {
            val inv = 1f / dx
            var t1 = (minX - ox) * inv
            var t2 = (maxX - ox) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = maxOf(tMin, t1)
            tMax = minOf(tMax, t2)
            if (tMin > tMax) return Float.MAX_VALUE
        }

        if (abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return Float.MAX_VALUE
        } else {
            val inv = 1f / dy
            var t1 = (minY - oy) * inv
            var t2 = (maxY - oy) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = maxOf(tMin, t1)
            tMax = minOf(tMax, t2)
            if (tMin > tMax) return Float.MAX_VALUE
        }

        if (abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return Float.MAX_VALUE
        } else {
            val inv = 1f / dz
            var t1 = (minZ - oz) * inv
            var t2 = (maxZ - oz) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = maxOf(tMin, t1)
            tMax = minOf(tMax, t2)
            if (tMin > tMax) return Float.MAX_VALUE
        }

        return tMin
    }
}
