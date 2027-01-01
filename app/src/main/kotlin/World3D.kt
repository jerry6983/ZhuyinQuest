package com.xiaobenzhang.zhuyin

import android.content.Context
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class WorldNode(val index: Int, val ci: Int, val li: Int, val z: Float, val chapter: Chapter, val level: Level) {
    /** 這個年級的第幾關 */
    val number: Int get() = index + 1
    val x: Float get() = World3D.pathX(z)
    val px: Float get() = x + 2.9f
}

class Gate(val ci: Int, val z: Float, val chapter: Chapter)

class Zone(val ci: Int, val z0: Float, val z1: Float)

/** 碰撞用的圓柱 */
class Collider(val x: Float, val z: Float, val r: Float)

/** 畫面上要疊的文字標籤 */
class Label(val node: WorldNode?, val gate: Gate?, val x: Float, val y: Float, val depth: Float) {
    val scale: Float get() = (16f / depth).coerceIn(0.5f, 1.15f)
}

private fun smooth(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun mixColor(a: Int, b: Int, t: Float): Int {
    val tt = t.coerceIn(0f, 1f)
    fun ch(sh: Int) = ((((a shr sh) and 0xFF) * (1 - tt)) + (((b shr sh) and 0xFF) * tt)).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

private fun shade(c: Int, f: Float): Int {
    fun ch(sh: Int) = (((c shr sh) and 0xFF) * f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/** 3D 冒險世界：可以自由走動，走到關卡台座就能開始挑戰 */
class World3D(ctx: Context, private val content: Content, private val progress: Progress, val grade: Int) {
    companion object {
        fun pathX(z: Float) = 5f * sin(z * 0.045f) + 2f * sin(z * 0.11f)

        // 溫暖、飽和度偏低的田園色調
        val ZONE_GROUND = intArrayOf(
            0xFF7FB069.toInt(), // 青翠山林
            0xFFE2B983.toInt(), // 沙漠
            0xFF8CC46A.toInt(), // 高山草原
            0xFFC9C27E.toInt(), // 地中海乾草
            0xFF8FCB6E.toInt(), // 整齊草坪
            0xFF6FA45A.toInt(), // 叢林
            0xFF9CCB6A.toInt(), // 熱帶
        )
        const val PATH_COLOR = 0xFFE8D3A2.toInt()
        const val WATER = 0xFF7EC8E3.toInt()
    }

    private val prefs = ctx.getSharedPreferences(if (grade == 1) "world" else "world$grade", Context.MODE_PRIVATE)
    val nodes = mutableListOf<WorldNode>()
    val gates = mutableListOf<Gate>()
    val zones = mutableListOf<Zone>()
    private val startZ: Float
    private val endZ: Float

    init {
        var z = 4f
        content.ofGrade(grade).forEach { (ci, ch) ->
            val z0 = z
            gates.add(Gate(ci, z + 4f, ch))
            z += 12f
            ch.levels.forEachIndexed { li, lv ->
                nodes.add(WorldNode(nodes.size, ci, li, z, ch, lv))
                z += 7.5f
            }
            zones.add(Zone(ci, z0, z + 2f))
            z += 6f
        }
        startZ = -6f
        endZ = z + 8f
    }

    // ── 地形 ──
    private fun zoneIndexAt(z: Float): Int {
        val i = zones.indexOfFirst { z < it.z1 + 3f }
        return if (i < 0) zones.size - 1 else i
    }

    @Suppress("UNUSED_PARAMETER")
    private fun inRiver(x: Float, z: Float): Float {
        val zn = zones.getOrNull(99) ?: return 0f
        if (z < zn.z0 - 4f || z > zn.z1 + 4f) return 0f
        val d = abs(x - (pathX(z) + 11f))
        val ends = smooth(zn.z0 - 4f, zn.z0 + 2f, z) * (1f - smooth(zn.z1 - 2f, zn.z1 + 4f, z))
        return (1f - smooth(2.2f, 3.6f, d)) * ends
    }

    fun height(x: Float, z: Float): Float {
        val d = abs(x - pathX(z))
        val k = smooth(3.5f, 11f, d)
        val base = 0.55f * sin(x * 0.08f + z * 0.031f) + 0.45f * sin(z * 0.07f - x * 0.052f) + 0.3f * sin(x * 0.21f) * sin(z * 0.17f)
        val edge = max(0f, d - 24f) * 0.11f
        val h = (base + 0.55f) * k + edge * k
        return h * (1f - inRiver(x, z)) - 0.25f * inRiver(x, z)
    }

    private fun groundColor(x: Float, z: Float, h: Float, rnd: Random): Int {
        val zi = zoneIndexAt(z)
        var c = ZONE_GROUND[zones[zi].ci % ZONE_GROUND.size]
        val next = zones.getOrNull(zi + 1)
        if (next != null) {
            val t = smooth(zones[zi].z1 - 4f, zones[zi].z1 + 4f, z)
            c = mixColor(c, ZONE_GROUND[next.ci % ZONE_GROUND.size], t)
        }
        c = shade(c, 0.94f + h * 0.05f + rnd.nextFloat() * 0.08f)
        val d = abs(x - pathX(z))
        c = mixColor(c, PATH_COLOR, 1f - smooth(1.5f, 2.3f, d))
        c = mixColor(c, WATER, inRiver(x, z))
        return c
    }

    // ── 進度 ──
    var stars = IntArray(nodes.size)
        private set
    var unlocked = BooleanArray(nodes.size)
        private set

    fun refresh() {
        stars = IntArray(nodes.size) { progress.stars(nodes[it].level.id) }
        unlocked = BooleanArray(nodes.size) { progress.unlocked(nodes[it].chapter, nodes[it].li) }
    }

    // ── 角色狀態（主執行緒） ──
    var px: Float = prefs.getFloat("x", nodes.firstOrNull()?.x ?: 0f)
        private set
    var pz: Float = prefs.getFloat("z", (nodes.firstOrNull()?.z ?: 10f) - 6f)
        private set
    private var py = 0f
    private var vy = 0f
    var camYaw = 0f
    var joyX = 0f
    var joyY = 0f
    private var time = 0f
    private var walk = 0f
    private var facing = 0f
    private var moving = false
    private var dirty = false
    private var autoTarget: WorldNode? = null
    private var arrive: (() -> Unit)? = null
    var nearNode: WorldNode? = null
        private set

    val autoWalking: Boolean get() = autoTarget != null

    @Volatile
    var frame: Frame? = null
        private set
    var labels: List<Label> = emptyList()
        private set

    fun walkTo(node: WorldNode, onArrive: (() -> Unit)?) {
        autoTarget = node
        arrive = onArrive
    }

    fun jump() {
        if (py <= 0.001f) vy = 7f
    }

    fun jumpTo(ci: Int, li: Int) {
        nodes.firstOrNull { it.ci == ci && it.li == li }?.let {
            px = it.x; pz = it.z; autoTarget = null; arrive = null
            save()
        }
    }

    private fun save() = prefs.edit().putFloat("x", px).putFloat("z", pz).apply()

    /** 下一個還沒過關、已開放的關卡（從目前位置往前找） */
    fun nextTarget(): WorldNode? {
        val here = nodes.indexOfLast { it.z <= pz + 0.1f }.coerceAtLeast(0)
        return (nodes.drop(here) + nodes.take(here)).firstOrNull { unlocked[it.index] && stars[it.index] == 0 }
    }

    fun chapterTarget(ci: Int): WorldNode? {
        val inCh = nodes.filter { it.ci == ci }
        return inCh.firstOrNull { unlocked[it.index] && stars[it.index] == 0 } ?: inCh.firstOrNull()
    }

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val v4 = FloatArray(4)
    private val o4 = FloatArray(4)

    private fun angleTo(from: Float, to: Float): Float {
        var d = to - from
        while (d > Math.PI) d -= (2 * Math.PI).toFloat()
        while (d < -Math.PI) d += (2 * Math.PI).toFloat()
        return d
    }

    fun update(dt: Float, w: Int, h: Int) {
        time += dt
        moving = false
        var dirX = 0f
        var dirZ = 0f
        var speed = 0f

        val target = autoTarget
        if (target != null) {
            val tx = target.x
            val tz = target.z
            val dist = hypot(tx - px, tz - pz)
            if (dist < 0.15f) {
                px = tx; pz = tz
                autoTarget = null
                save()
                val cb = arrive
                arrive = null
                cb?.invoke()
            } else {
                dirX = (tx - px) / dist; dirZ = (tz - pz) / dist
                speed = (dist * 1.3f).coerceIn(7f, 55f)
                val step = min(dist, speed * dt)
                px += dirX * step; pz += dirZ * step
                moving = true
                walk += step * 2.2f
                // 自動走路時鏡頭跟在後面
                camYaw += angleTo(camYaw, atan2(dirX, dirZ)) * min(1f, dt * 2.5f)
            }
        } else {
            val mag = hypot(joyX, joyY).coerceAtMost(1f)
            if (mag > 0.08f) {
                val fx = sin(camYaw); val fz = cos(camYaw)
                val rx = -cos(camYaw); val rz = sin(camYaw)
                dirX = fx * joyY + rx * joyX
                dirZ = fz * joyY + rz * joyX
                val dl = hypot(dirX, dirZ)
                dirX /= dl; dirZ /= dl
                speed = 7.5f * mag
                px += dirX * speed * dt
                pz += dirZ * speed * dt
                resolveCollisions()
                px = px.coerceIn(-85f, 85f)
                pz = pz.coerceIn(startZ - 30f, endZ + 30f)
                moving = true
                walk += speed * dt * 2.2f
                if (joyY > 0.3f) camYaw += angleTo(camYaw, atan2(dirX, dirZ)) * min(1f, dt * 1.2f * joyY)
                dirty = true
            } else if (dirty) {
                dirty = false
                save()
            }
        }
        if (moving) {
            val heading = Math.toDegrees(atan2(dirX.toDouble(), dirZ.toDouble())).toFloat()
            var diff = heading - facing
            while (diff > 180f) diff -= 360f
            while (diff < -180f) diff += 360f
            facing += diff * (dt * 12f).coerceAtMost(1f)
        }
        // 跳躍
        if (py > 0f || vy > 0f) {
            vy -= 20f * dt
            py = max(0f, py + vy * dt)
            if (py == 0f) vy = 0f
        }

        nearNode = nodes.minByOrNull { hypot(it.px - px, it.z - pz) }?.takeIf { hypot(it.px - px, it.z - pz) < 3.4f }

        val gy = height(px, pz)
        val camD = 8.5f
        val ex = px - sin(camYaw) * camD
        val ez = pz - cos(camYaw) * camD
        val ey = max(gy + 4.8f, height(ex, ez) + 1.6f)
        val eye = floatArrayOf(ex, ey, ez)
        val center = floatArrayOf(px + sin(camYaw) * 2.5f, gy + 1.5f, pz + cos(camYaw) * 2.5f)
        val parts = ArrayList<Part>(96)
        addHeroShadow(parts, gy)
        addGems(parts)
        addButterflies(parts)
        movePet(dt)
        addPetShadow(parts)
        frame = Frame(eye, center, parts, listOf(Actor(hero, tf(px, gy + py, pz, ry = facing), heroFrame()), Actor(pet, petMatrix(), petFrame())))

        if (w > 0 && h > 0) {
            Matrix.perspectiveM(proj, 0, CAM_FOV, w.toFloat() / h, CAM_NEAR, CAM_FAR)
            Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], center[0], center[1], center[2], 0f, 1f, 0f)
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
            val out = ArrayList<Label>()
            for (n in nodes) {
                if (hypot(n.px - px, n.z - pz) > 50f) continue
                project(n.px, height(n.px, n.z) + 3.4f, n.z, w, h)?.let { (x, y, dep) -> out.add(Label(n, null, x, y, dep)) }
            }
            for (g in gates) {
                if (hypot(pathX(g.z) - px, g.z - pz) > 70f) continue
                project(pathX(g.z), 9.0f, g.z, w, h)?.let { (x, y, dep) -> out.add(Label(null, g, x, y, dep)) }
            }
            labels = out.sortedByDescending { it.depth }
        }
    }

    // ── 柴柴：跟在主角旁邊跑，停下來就轉過來搖尾巴 ──
    val pet = ActorData(ctx.assets.open("shiba.bin").use { it.readBytes() })
    private var dogX = px + 1.3f
    private var dogZ = pz - 0.4f
    private var dogFacing = 180f
    private var dogRun = false
    private var dogClock = 0f

    private fun movePet(dt: Float) {
        val f = Math.toRadians(facing.toDouble()).toFloat()
        // 目標：主角的右後方
        val tx = px - sin(f) * 0.9f - cos(f) * 1.35f
        val tz = pz - cos(f) * 0.9f + sin(f) * 1.35f
        var dist = hypot(tx - dogX, tz - dogZ)
        if (dist > 30f) { dogX = tx; dogZ = tz; dist = 0f } // 從別的地方傳送過來
        val run = if (dogRun) dist > 0.25f else dist > (if (moving) 0.6f else 1.6f)
        if (run != dogRun) { dogRun = run; dogClock = 0f }
        val want: Float
        if (run) {
            val dx = (tx - dogX) / dist
            val dz = (tz - dogZ) / dist
            val speed = (dist * 4.5f).coerceIn(2.5f, 60f)
            val step = min(dist, speed * dt)
            dogX += dx * step; dogZ += dz * step
            dogClock += dt * (speed / 6f).coerceIn(0.8f, 1.7f)
            want = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
        } else {
            dogClock += dt
            want = Math.toDegrees(camYaw.toDouble()).toFloat() + 200f // 面向鏡頭
        }
        var diff = (want - dogFacing) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        dogFacing += diff * (dt * if (run) 10f else 4f).coerceAtMost(1f)
    }

    private fun petMatrix(): FloatArray = tf(dogX, height(dogX, dogZ), dogZ, ry = dogFacing)

    private fun petFrame(): Int =
        if (dogRun) ((dogClock / pet.runTime * pet.runFrames).toInt() % pet.runFrames)
        else pet.runFrames + (dogClock / pet.idleTime * pet.idleFrames).toInt() % pet.idleFrames

    private fun addPetShadow(parts: MutableList<Part>) {
        parts.add(Part(Part.CYLINDER, tf(dogX, height(dogX, dogZ) + 0.05f, dogZ, 0.95f, 0.02f, 1.15f, ry = dogFacing), 0xFF5E7A4A.toInt()))
    }

    private fun resolveCollisions() {
        val cols = cachedColliders ?: return
        repeat(2) {
            for (c in cols) {
                if (abs(c.z - pz) > c.r + 1f || abs(c.x - px) > c.r + 1f) continue
                val dx = px - c.x
                val dz = pz - c.z
                val d = hypot(dx, dz)
                val min = c.r + 0.4f
                if (d < min && d > 1e-4f) {
                    px = c.x + dx / d * min
                    pz = c.z + dz / d * min
                }
            }
        }
    }

    private fun project(x: Float, y: Float, z: Float, w: Int, h: Int): Triple<Float, Float, Float>? {
        v4[0] = x; v4[1] = y; v4[2] = z; v4[3] = 1f
        Matrix.multiplyMV(o4, 0, vp, 0, v4, 0)
        if (o4[3] < 0.5f) return null
        val nx = o4[0] / o4[3]
        val ny = o4[1] / o4[3]
        if (nx < -1.3f || nx > 1.3f || ny < -1.4f || ny > 1.4f) return null
        return Triple((nx + 1f) / 2f * w, (1f - ny) / 2f * h, o4[3])
    }

    // ── 小主角：戴黃帽、背紅書包的小學生（GPT 設計、Blender 建模） ──
    val hero = ActorData(ctx.assets.open("hero.bin").use { it.readBytes() })

    private fun heroFrame(): Int = when {
        py > 0.05f -> hero.jumpFrame
        // walk 每走一圈（2π）= 左右腳各跨一步
        moving -> ((walk / (2f * Math.PI.toFloat()) * hero.runFrames).toInt()) % hero.runFrames
        else -> hero.runFrames + (time / hero.idleTime * hero.idleFrames).toInt() % hero.idleFrames
    }

    private fun addHeroShadow(parts: MutableList<Part>, ground: Float) {
        val s = (1f - py * 0.15f).coerceIn(0.5f, 1f)
        parts.add(Part(Part.CYLINDER, tf(px, ground + 0.05f, pz, 1.1f * s, 0.02f, 1.1f * s), 0xFF5E7A4A.toInt()))
    }

    private fun addGems(parts: MutableList<Part>) {
        for (n in nodes) {
            if (abs(n.z - pz) > 70f) continue
            val i = n.index
            val gy = height(n.px, n.z)
            if (unlocked.getOrElse(i) { false }) {
                val passed = stars.getOrElse(i) { 0 } > 0
                val y = gy + 2.45f + sin(time * 2.2f + i) * 0.18f
                val col = if (passed) 0xFFFFD166.toInt() else n.chapter.color.toArgb()
                parts.add(Part(Part.GEM, tf(n.px, y, n.z, 0.8f, 1.15f, 0.8f, ry = time * 70f + i * 20f), col))
            } else {
                parts.add(Part(Part.SPHERE, tf(n.px, gy + 1.75f, n.z, 0.55f, 0.55f, 0.55f), 0xFF9E9E9E.toInt()))
            }
        }
    }

    private val butterflyCols = intArrayOf(0xFFFFF3B0.toInt(), 0xFFFFC6D9.toInt(), 0xFFC9E4FF.toInt(), 0xFFFFFFFF.toInt())

    private fun addButterflies(parts: MutableList<Part>) {
        val start = ((pz - 40f) / 7f).toInt()
        for (k in start..start + 12) {
            val bz0 = k * 7f
            val side = if (k % 2 == 0) 1f else -1f
            val bx0 = pathX(bz0) + side * (4f + (k * 37 % 9))
            val t = time * 0.6f + k
            val bx = bx0 + sin(t) * 2.2f
            val bz = bz0 + cos(t * 0.8f) * 2.2f
            val by = height(bx, bz) + 1.1f + sin(time * 2.3f + k) * 0.4f
            val flap = 15f + abs(sin(time * 14f + k)) * 60f
            val col = butterflyCols[((k % 4) + 4) % 4]
            val heading = Math.toDegrees(atan2(cos(t).toDouble(), -sin(t * 0.8f).toDouble())).toFloat()
            for (s in listOf(-1f, 1f)) {
                parts.add(Part(Part.SPHERE, tf(bx, by, bz, 0.26f, 0.03f, 0.2f, ry = heading, rz = s * flap).also {
                    Matrix.translateM(it, 0, s * 0.45f, 0f, 0f)
                }, col))
            }
        }
    }

    // ── 靜態場景（只建一次） ──
    @Volatile
    private var cachedStatic: MeshBuilder? = null
    @Volatile
    private var cachedColliders: List<Collider>? = null

    fun staticMesh(): MeshBuilder = cachedStatic ?: synchronized(this) {
        cachedStatic ?: buildStatic().also { cachedStatic = it }
    }

    private fun buildStatic(): MeshBuilder {
        val b = MeshBuilder()
        val cols = ArrayList<Collider>()
        val rnd = Random(7)
        fun r(a: Float, c: Float) = a + rnd.nextFloat() * (c - a)

        // 起伏的草地（每個頂點有自己的顏色）
        val step = 2.5f
        var gz = startZ - 45f
        val crnd = Random(3)
        while (gz < endZ + 45f) {
            var gx = -95f
            while (gx < 95f) {
                val x0 = gx; val x1 = gx + step; val z0 = gz; val z1 = gz + step
                val h00 = height(x0, z0); val h10 = height(x1, z0); val h01 = height(x0, z1); val h11 = height(x1, z1)
                val c00 = groundColor(x0, z0, h00, crnd); val c10 = groundColor(x1, z0, h10, crnd)
                val c01 = groundColor(x0, z1, h01, crnd); val c11 = groundColor(x1, z1, h11, crnd)
                b.triC(x0, h00, z0, c00, x1, h10, z0, c10, x1, h11, z1, c11)
                b.triC(x0, h00, z0, c00, x1, h11, z1, c11, x0, h01, z1, c01)
                gx += step
            }
            gz += step
        }

        // 小路上的踏腳石
        var z = startZ - 20f
        while (z < endZ + 20f) {
            if (rnd.nextFloat() < 0.5f) {
                val x = pathX(z) + r(-1.2f, 1.2f)
                b.cylinder(tf(x, 0.02f, z, r(0.5f, 0.9f), 0.06f, r(0.5f, 0.8f), ry = r(0f, 90f)), 0xFFD9CBB0.toInt(), 7)
            }
            z += 1.3f
        }

        // 關卡台座
        for (n in nodes) {
            val gy = height(n.px, n.z)
            b.cylinder(tf(n.px, gy + 0.5f, n.z, 1.6f, 1.2f, 1.6f), 0xFFF4EEE3.toInt(), 14, bottom = 0xFFC9BFAE.toInt())
            b.cylinder(tf(n.px, gy + 1.15f, n.z, 1.9f, 0.16f, 1.9f), n.chapter.color.toArgb(), 14)
            cols.add(Collider(n.px, n.z, 0.95f))
        }

        // 章節拱門（木頭鳥居風的簡單門框）
        for (g in gates) {
            val x = pathX(g.z)
            val col = g.chapter.color.toArgb()
            for (s in listOf(-3.4f, 3.4f)) {
                // 門框做得比鏡頭高，鏡頭穿過拱門時才不會卡在橫樑中間
                b.cylinder(tf(x + s, 3.8f, g.z, 0.6f, 7.6f, 0.6f), 0xFF8D6E63.toInt(), 8)
                cols.add(Collider(x + s, g.z, 0.4f))
            }
            b.box(tf(x, 7.5f, g.z, 8.2f, 0.5f, 0.7f), col)
            b.box(tf(x, 6.8f, g.z, 7.2f, 0.3f, 0.5f), 0xFF8D6E63.toInt())
            for (s in listOf(-2.2f, 0f, 2.2f)) b.sphere(tf(x + s, 7.95f, g.z, 0.5f, 0.5f, 0.5f), 0xFFFFE08A.toInt(), 4, 6)
        }

        // 各區的景物
        for (zn in zones) {
            var zz = zn.z0 - 2f
            while (zz < zn.z1 + 2f) {
                for (side in listOf(-1f, 1f)) {
                    val x = pathX(zz) + side * r(5f, 40f)
                    val zj = zz + r(-1.2f, 1.2f)
                    if (nodes.any { abs(it.z - zj) < 2.5f && abs(it.px - x) < 3f }) continue
                    if (inRiver(x, zj) > 0.05f) continue
                    scenery(b, cols, zn.ci % 7, x, zj, rnd, side)
                }
                zz += 2.3f
            }
            special(b, cols, zn, rnd)
        }

        // 到處都有的小草和野花
        var tz = startZ - 30f
        while (tz < endZ + 30f) {
            repeat(10) {
                val x = r(-70f, 70f)
                val zz = tz + r(0f, 3f)
                if (abs(x - pathX(zz)) < 2.4f || inRiver(x, zz) > 0.05f) return@repeat
                val gy = height(x, zz)
                val zc = ZONE_GROUND[zones[zoneIndexAt(zz)].ci % ZONE_GROUND.size]
                if (rnd.nextFloat() < 0.7f) {
                    for (k in 0 until 3) {
                        b.cone(tf(x + r(-0.3f, 0.3f), gy + 0.25f, zz + r(-0.3f, 0.3f), 0.18f, r(0.4f, 0.7f), 0.18f, rz = r(-15f, 15f)),
                            shade(zc, 1.15f), 4, bottom = shade(zc, 0.8f))
                    }
                } else {
                    val pc = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFE27A.toInt(), 0xFFF6A6C1.toInt(), 0xFFB9A6F2.toInt())
                    b.sphere(tf(x, gy + 0.3f, zz, 0.22f, 0.16f, 0.22f), pc[rnd.nextInt(pc.size)], 2, 4)
                    b.cylinder(tf(x, gy + 0.12f, zz, 0.04f, 0.26f, 0.04f), shade(zc, 0.85f), 3)
                }
            }
            tz += 3f
        }

        // 遠方的山（被霧染成淡藍綠色）
        var mz = startZ - 60f
        while (mz < endZ + 80f) {
            for (side in listOf(-1f, 1f)) {
                val x = side * r(100f, 140f)
                val rr = r(18f, 34f)
                val hh = r(16f, 34f)
                b.cone(tf(x, hh / 2f - 1f, mz, rr * 2f, hh, rr * 2f), 0xFF7FA88A.toInt(), 10, bottom = 0xFF5F8A6A.toInt())
            }
            mz += r(18f, 30f)
        }

        // 蓬鬆的積雲：上面亮白、下面帶一點紫灰
        var cz = startZ - 40f
        while (cz < endZ + 80f) {
            val x = r(-90f, 90f)
            val y = r(26f, 42f)
            val s = r(4f, 8f)
            val n = 4 + rnd.nextInt(4)
            for (k in 0 until n) {
                val ox = r(-1.6f, 1.6f) * s
                val oy = r(0f, 0.8f) * s
                val oz = r(-0.7f, 0.7f) * s
                val ss = s * r(0.9f, 1.6f)
                b.sphere(tf(x + ox, y + oy, cz + oz, ss * 1.4f, ss, ss * 1.2f), 0xFFFFFFFF.toInt(), 5, 9, bottom = 0xFFD9D3EA.toInt())
            }
            cz += r(14f, 26f)
        }
        cachedColliders = cols
        return b
    }

    /** 圓滾滾的大樹：好幾團樹葉疊在一起，上亮下暗 */
    private fun lushTree(b: MeshBuilder, cols: MutableList<Collider>, x: Float, z: Float, s: Float, leaf: Int, rnd: Random) {
        val gy = height(x, z)
        b.cone(tf(x, gy + 0.35f * s, z, 0.9f * s, 0.7f * s, 0.9f * s), 0xFF7A5A44.toInt(), 7)
        b.cylinder(tf(x, gy + 1.3f * s, z, 0.42f * s, 2.6f * s, 0.42f * s), 0xFF7A5A44.toInt(), 7, bottom = 0xFF5E4334.toInt())
        val n = 4 + rnd.nextInt(3)
        for (k in 0 until n) {
            val a = rnd.nextFloat() * 6.283f
            val rr = if (k == 0) 0f else (0.6f + rnd.nextFloat() * 0.6f) * s
            val sz = (if (k == 0) 2.6f else 1.6f + rnd.nextFloat() * 0.9f) * s
            val yy = gy + (if (k == 0) 3.3f else 2.6f + rnd.nextFloat() * 1.4f) * s
            b.sphere(tf(x + cos(a) * rr, yy, z + sin(a) * rr, sz, sz * 0.85f, sz), shade(leaf, 1.18f), 5, 8, bottom = shade(leaf, 0.72f))
        }
        cols.add(Collider(x, z, 0.45f * s))
    }

    private fun pine(b: MeshBuilder, cols: MutableList<Collider>, x: Float, z: Float, s: Float, leaf: Int) {
        val gy = height(x, z)
        b.cylinder(tf(x, gy + 0.6f * s, z, 0.32f * s, 1.2f * s, 0.32f * s), 0xFF6D4C41.toInt(), 6)
        b.cone(tf(x, gy + 1.9f * s, z, 2.2f * s, 2.0f * s, 2.2f * s), shade(leaf, 1.1f), 8, bottom = shade(leaf, 0.75f))
        b.cone(tf(x, gy + 3.0f * s, z, 1.6f * s, 1.7f * s, 1.6f * s), shade(leaf, 1.2f), 8, bottom = shade(leaf, 0.8f))
        cols.add(Collider(x, z, 0.4f * s))
    }

    private fun flower(b: MeshBuilder, x: Float, z: Float, col: Int, h: Float = 0.8f) {
        val gy = height(x, z)
        b.cylinder(tf(x, gy + h / 2f, z, 0.08f, h, 0.08f), 0xFF5B8C3E.toInt(), 4)
        for (k in 0 until 5) {
            val a = k * 72f * Math.PI.toFloat() / 180f
            b.sphere(tf(x + cos(a) * 0.22f, gy + h, z + sin(a) * 0.22f, 0.26f, 0.12f, 0.26f), col, 3, 5)
        }
        b.sphere(tf(x, gy + h + 0.04f, z, 0.2f, 0.16f, 0.2f), 0xFFFFD166.toInt(), 3, 5)
    }

    private fun rock(b: MeshBuilder, cols: MutableList<Collider>, x: Float, z: Float, s: Float) {
        val gy = height(x, z)
        b.sphere(tf(x, gy + 0.2f * s, z, 1.4f * s, 0.8f * s, 1.1f * s), 0xFFC4C0B6.toInt(), 3, 6, bottom = 0xFF8F8A80.toInt())
        if (s > 1.1f) cols.add(Collider(x, z, 0.6f * s))
    }

    private fun cottage(b: MeshBuilder, cols: MutableList<Collider>, x: Float, z: Float, roof: Int, face: Float) {
        val gy = height(x, z)
        b.box(tf(x, gy + 1.5f, z, 5f, 3f, 4.4f, ry = face), 0xFFFBF3E4.toInt())
        b.cone(tf(x, gy + 4.0f, z, 7.6f, 2.2f, 6.6f, ry = face + 45f), roof, 4, bottom = shade(roof, 0.8f))
        b.box(tf(x, gy + 3.9f, z + 1.2f, 0.6f, 1.6f, 0.6f, ry = face), 0xFFB0A090.toInt()) // 煙囪
        val rad = Math.toRadians(face.toDouble()).toFloat()
        val fx = sin(rad); val fz = cos(rad)
        b.box(tf(x + fx * 2.21f, gy + 0.9f, z + fz * 2.21f, 1.0f, 1.8f, 0.1f, ry = face), 0xFF8D6E63.toInt())
        for (s in listOf(-1.5f, 1.5f)) {
            b.box(tf(x + fx * 2.21f + fz * s, gy + 1.9f, z + fz * 2.21f - fx * s, 0.9f, 0.8f, 0.1f, ry = face), 0xFFA9D6E5.toInt())
        }
        cols.add(Collider(x, z, 3.0f))
    }

    private fun palm(b: MeshBuilder, cols: MutableList<Collider>, x: Float, z: Float, s: Float, rnd: Random) {
        val gy = height(x, z)
        val lean = rnd.nextFloat() * 14f - 7f
        b.cylinder(tf(x, gy + 2.2f * s, z, 0.32f * s, 4.4f * s, 0.32f * s, rz = lean), 0xFF9C7A54.toInt(), 6, bottom = 0xFF7A5E40.toInt())
        val top = gy + 4.4f * s
        val tx = x - sin(Math.toRadians(lean.toDouble())).toFloat() * 2.2f * s
        for (k in 0 until 7) {
            val a = k * 360f / 7f + rnd.nextFloat() * 20f
            b.box(tf(tx, top, z, 0.5f * s, 0.08f * s, 2.8f * s, ry = a, rx = 22f).also { Matrix.translateM(it, 0, 0f, 0f, 0.5f) }, 0xFF5E9E4A.toInt())
        }
        b.sphere(tf(tx, top - 0.1f, z, 0.6f * s, 0.5f * s, 0.6f * s), 0xFF7A5E40.toInt(), 3, 5)
        cols.add(Collider(x, z, 0.35f * s))
    }

    private fun cypress(b: MeshBuilder, cols: MutableList<Collider>, x: Float, z: Float, s: Float) {
        val gy = height(x, z)
        b.cylinder(tf(x, gy + 0.4f * s, z, 0.25f * s, 0.8f * s, 0.25f * s), 0xFF6D4C41.toInt(), 5)
        b.sphere(tf(x, gy + 3.0f * s, z, 1.3f * s, 5f * s, 1.3f * s), 0xFF3F7A45.toInt(), 5, 8, bottom = 0xFF2A5530.toInt())
        cols.add(Collider(x, z, 0.5f * s))
    }

    private fun camel(b: MeshBuilder, x: Float, z: Float, face: Float) {
        val gy = height(x, z)
        val c = 0xFFD8B27A.toInt()
        val r = Math.toRadians(face.toDouble()).toFloat()
        val fx = sin(r); val fz = cos(r)
        b.box(tf(x, gy + 1.7f, z, 0.9f, 0.8f, 2.0f, ry = face), c)
        b.sphere(tf(x, gy + 2.25f, z, 0.8f, 0.7f, 0.8f), shade(c, 1.05f), 4, 6)
        for (dx in listOf(-0.3f, 0.3f)) for (dz in listOf(-0.7f, 0.7f)) {
            b.box(tf(x + fz * dx + fx * dz, gy + 0.65f, z - fx * dx + fz * dz, 0.2f, 1.3f, 0.2f, ry = face), shade(c, 0.9f))
        }
        b.box(tf(x + fx * 1.15f, gy + 2.3f, z + fz * 1.15f, 0.3f, 1.3f, 0.3f, ry = face, rx = 25f), c)
        b.box(tf(x + fx * 1.5f, gy + 2.95f, z + fz * 1.5f, 0.35f, 0.35f, 0.7f, ry = face), c)
    }

    private fun llama(b: MeshBuilder, x: Float, z: Float, face: Float, col: Int) {
        val gy = height(x, z)
        val r = Math.toRadians(face.toDouble()).toFloat()
        val fx = sin(r); val fz = cos(r)
        b.sphere(tf(x, gy + 1.2f, z, 0.8f, 0.75f, 1.4f, ry = face), col, 4, 7)
        for (dx in listOf(-0.22f, 0.22f)) for (dz in listOf(-0.45f, 0.45f)) {
            b.box(tf(x + fz * dx + fx * dz, gy + 0.45f, z - fx * dx + fz * dz, 0.16f, 0.9f, 0.16f, ry = face), shade(col, 0.85f))
        }
        b.box(tf(x + fx * 0.6f, gy + 1.9f, z + fz * 0.6f, 0.3f, 1.2f, 0.3f, ry = face), col)
        b.box(tf(x + fx * 0.75f, gy + 2.5f, z + fz * 0.75f, 0.32f, 0.32f, 0.55f, ry = face), col)
        for (s in listOf(-0.1f, 0.1f)) b.box(tf(x + fx * 0.65f + fz * s, gy + 2.78f, z + fz * 0.65f - fx * s, 0.07f, 0.22f, 0.07f, ry = face), col)
    }

    private fun scenery(b: MeshBuilder, cols: MutableList<Collider>, kind: Int, x: Float, z: Float, rnd: Random, side: Float) {
        val pick = rnd.nextFloat()
        val s = 0.85f + rnd.nextFloat() * 0.7f
        val gy = height(x, z)
        val far = abs(x - pathX(z))
        when (kind) {
            0 -> when { // 青山、松樹
                far > 20f && pick < 0.3f -> {
                    val rr = 6f + rnd.nextFloat() * 6f; val hh = 8f + rnd.nextFloat() * 10f
                    b.cone(tf(x, gy + hh / 2f - 0.5f, z, rr * 2f, hh, rr * 2f), 0xFF6E9E5E.toInt(), 9, bottom = 0xFF4E7A44.toInt())
                    cols.add(Collider(x, z, rr * 0.85f))
                }
                pick < 0.6f -> pine(b, cols, x, z, s, 0xFF3F7148.toInt())
                pick < 0.85f -> lushTree(b, cols, x, z, s, 0xFF5FA154.toInt(), rnd)
                else -> rock(b, cols, x, z, s)
            }
            1 -> when { // 紅色岩壁、沙漠、棕櫚
                far > 13f && pick < 0.45f -> {
                    val w = 4f + rnd.nextFloat() * 6f; val h = 8f + rnd.nextFloat() * 12f
                    val col = if (rnd.nextBoolean()) 0xFFC8765A.toInt() else 0xFFB85F45.toInt()
                    b.box(tf(x, gy + h / 2f - 0.5f, z, w, h, w * 0.9f, ry = rnd.nextFloat() * 40f), col)
                    b.sphere(tf(x, gy + h - 0.5f, z, w * 1.05f, 2.2f, w * 0.95f), shade(col, 1.08f), 3, 6)
                    cols.add(Collider(x, z, w * 0.62f))
                }
                pick < 0.6f -> palm(b, cols, x, z, s, rnd)
                pick < 0.8f -> rock(b, cols, x, z, s * 1.2f)
                else -> b.sphere(tf(x, gy + 0.3f, z, 1.2f, 0.6f, 1.0f), 0xFF9AAE6A.toInt(), 3, 6) // 沙漠灌木
            }
            2 -> when { // 梯田、石屋、羊駝
                far > 9f && pick < 0.35f -> { // 一階一階的梯田
                    for (k in 0 until 4) {
                        val w = 9f - k * 1.8f
                        b.box(tf(x, gy + 0.35f + k * 0.7f, z, w, 0.7f, 4.2f), if (k % 2 == 0) 0xFF8CC46A.toInt() else 0xFF7FB65E.toInt())
                        b.box(tf(x, gy + 0.05f + k * 0.7f, z + 2.1f, w, 0.7f, 0.15f), 0xFFA9A398.toInt())
                    }
                    cols.add(Collider(x, z, 3.5f))
                }
                pick < 0.5f -> { // 石屋 + 茅草屋頂
                    b.box(tf(x, gy + 0.9f, z, 2.6f, 1.8f, 2.2f), 0xFFB0A898.toInt())
                    b.cone(tf(x, gy + 2.5f, z, 3.8f, 1.6f, 3.4f, ry = 45f), 0xFFC9A45A.toInt(), 4)
                    cols.add(Collider(x, z, 1.5f))
                }
                pick < 0.7f -> llama(b, x, z, rnd.nextFloat() * 360f, if (rnd.nextBoolean()) 0xFFF5F0E6.toInt() else 0xFFC9A27E.toInt())
                else -> lushTree(b, cols, x, z, s * 0.85f, 0xFF5E9E52.toInt(), rnd)
            }
            3 -> when { // 柏樹、橄欖樹、石柱
                pick < 0.4f -> cypress(b, cols, x, z, s)
                pick < 0.7f -> lushTree(b, cols, x, z, s * 0.8f, 0xFF8FA36A.toInt(), rnd)
                pick < 0.85f -> { // 倒下的古石柱
                    b.cylinder(tf(x, gy + 0.45f, z, 0.9f, 3.4f, 0.9f, rz = 90f, ry = rnd.nextFloat() * 180f), 0xFFE8D9B5.toInt(), 8)
                    cols.add(Collider(x, z, 1.4f))
                }
                else -> rock(b, cols, x, z, s)
            }
            4 -> when { // 整齊的花園
                pick < 0.35f -> cypress(b, cols, x, z, s * 0.9f)
                pick < 0.75f -> {
                    val pc = intArrayOf(0xFFF28FAD.toInt(), 0xFFFFD166.toInt(), 0xFFFF9F80.toInt(), 0xFFFFFFFF.toInt())
                    for (k in 0 until 4) flower(b, x + rnd.nextFloat() * 2f, z + rnd.nextFloat() * 2f, pc[rnd.nextInt(pc.size)])
                }
                else -> lushTree(b, cols, x, z, s, 0xFF6FAF5C.toInt(), rnd)
            }
            5 -> when { // 叢林
                pick < 0.45f -> palm(b, cols, x, z, s, rnd)
                pick < 0.8f -> lushTree(b, cols, x, z, s * 1.1f, 0xFF3F8A4A.toInt(), rnd)
                else -> { // 大葉子灌木
                    for (k in 0 until 5) b.box(tf(x, gy + 0.5f, z, 0.7f, 0.06f, 1.8f, ry = k * 72f, rx = -30f).also { Matrix.translateM(it, 0, 0f, 0f, 0.4f) }, 0xFF4E9A4A.toInt())
                }
            }
            else -> when { // 熱帶海岸
                far > 18f && pick < 0.25f -> { // 圓圓的岩山
                    val rr = 4f + rnd.nextFloat() * 4f; val hh = 8f + rnd.nextFloat() * 8f
                    b.sphere(tf(x, gy + hh * 0.35f, z, rr * 2f, hh, rr * 2f), 0xFF7E9A6A.toInt(), 6, 9, bottom = 0xFF5E7A50.toInt())
                    cols.add(Collider(x, z, rr * 0.9f))
                }
                pick < 0.6f -> palm(b, cols, x, z, s, rnd)
                pick < 0.85f -> lushTree(b, cols, x, z, s, 0xFF4FA05A.toInt(), rnd)
                else -> flower(b, x, z, 0xFFFF7A9C.toInt(), 1.1f)
            }
        }
    }

    /** 每一區的地標（都用簡單的幾何形狀蓋出來） */
    private fun special(b: MeshBuilder, cols: MutableList<Collider>, zn: Zone, rnd: Random) {
        val mid = (zn.z0 + zn.z1) / 2f
        when (zn.ci % 7) {
            0 -> { // 沿著山脊蜿蜒的城牆和烽火台
                val stone = 0xFFB9AE9A.toInt()
                var z = zn.z0 - 6f
                var n = 0
                while (z < zn.z1 + 6f) {
                    val x = pathX(z) + 17f + sin(z * 0.09f) * 6f
                    val x2 = pathX(z + 2f) + 17f + sin((z + 2f) * 0.09f) * 6f
                    val g0 = height(x, z)
                    val gy = g0 + 1.2f + sin(z * 0.05f) * 1.2f
                    val ang = Math.toDegrees(atan2((x2 - x).toDouble(), 2.0)).toFloat()
                    val wallH = gy + 1.6f - (g0 - 0.5f)
                    b.box(tf(x, (gy + 1.6f + g0 - 0.5f) / 2f, z, 2.6f, wallH, 2.3f, ry = ang), stone)
                    b.box(tf(x, gy + 1.65f, z, 2.7f, 0.12f, 2.3f, ry = ang), 0xFF9C9180.toInt())
                    for (sd in listOf(-1.2f, 1.2f)) b.box(tf(x + sd, gy + 2.0f, z, 0.35f, 0.6f, 0.9f, ry = ang), stone)
                    cols.add(Collider(x, z, 1.5f))
                    if (n % 7 == 0) { // 烽火台
                        b.box(tf(x, gy + 1.0f, z, 4.6f, 7f, 4.6f, ry = ang), 0xFFC4B9A4.toInt())
                        for (dx in listOf(-1.8f, 0f, 1.8f)) for (dz in listOf(-1.8f, 1.8f)) b.box(tf(x + dx, gy + 4.8f, z + dz, 0.8f, 0.7f, 0.5f, ry = ang), stone)
                        b.box(tf(x, gy + 0.8f, z, 1.2f, 1.8f, 4.7f, ry = ang), 0xFF5E4A3A.toInt())
                        cols.add(Collider(x, z, 2.8f))
                    }
                    z += 2f; n++
                }
            }
            1 -> { // 刻在紅色岩壁上的寶庫
                val x = pathX(zn.z1 - 6f) + 20f
                val z = zn.z1 - 6f
                val gy = height(x, z)
                val rockC = 0xFFB85F45.toInt()
                val carve = 0xFFE39A78.toInt()
                b.box(tf(x + 4f, gy + 9f, z, 10f, 18f, 26f), rockC)
                b.box(tf(x - 1f, gy + 0.4f, z, 1.6f, 0.8f, 13f), carve)
                for (k in -2..2) b.cylinder(tf(x - 1.2f, gy + 3.4f, z + k * 2.4f, 0.9f, 6f, 0.9f), carve, 8)
                b.box(tf(x - 1.2f, gy + 6.8f, z, 1.4f, 0.8f, 13f), carve)
                b.cone(tf(x - 1.2f, gy + 8.2f, z, 1.2f, 2.2f, 13f, rx = 0f), carve, 4)
                b.box(tf(x - 0.9f, gy + 2.6f, z, 0.5f, 5f, 2.2f), 0xFF5A2E22.toInt())
                b.cylinder(tf(x - 1.2f, gy + 11.5f, z, 3.4f, 4f, 3.4f), carve, 10)
                b.cone(tf(x - 1.2f, gy + 14.2f, z, 3.8f, 1.6f, 3.8f), carve, 10)
                for (k in listOf(-1, 1)) {
                    b.box(tf(x - 1.2f, gy + 11.5f, z + k * 4.6f, 1.4f, 4f, 3f), carve)
                    b.cone(tf(x - 1.2f, gy + 14f, z + k * 4.6f, 1.6f, 1.2f, 3.2f), carve, 4)
                }
                cols.add(Collider(x + 4f, z, 8f)); cols.add(Collider(x + 4f, z - 9f, 6f)); cols.add(Collider(x + 4f, z + 9f, 6f))
                camel(b, pathX(mid) - 8f, mid, 30f)
                camel(b, pathX(mid + 6f) - 11f, mid + 6f, 10f)
            }
            2 -> { // 高聳的山峰和山上的石頭城
                val x = pathX(zn.z1) + 24f
                val z = zn.z1 + 2f
                val gy = height(x, z)
                b.cone(tf(x, gy + 15f, z, 20f, 32f, 20f), 0xFF5F9A5A.toInt(), 12, bottom = 0xFF3F6E44.toInt())
                b.cone(tf(x - 9f, gy + 7f, z - 6f, 12f, 16f, 12f), 0xFF6EA866.toInt(), 10, bottom = 0xFF4A7A4A.toInt())
                cols.add(Collider(x, z, 9f))
                for (i in 0 until 6) for (j in 0 until 3) {
                    val hx = pathX(mid) - 14f - j * 3.2f
                    val hz = mid - 8f + i * 3.2f
                    b.box(tf(hx, height(hx, hz) + 0.6f, hz, 2.6f, 1.2f, 2.6f), 0xFFB0A898.toInt())
                }
                cols.add(Collider(pathX(mid) - 17f, mid, 6f))
                llama(b, pathX(mid) + 7f, mid + 3f, 200f, 0xFFF5F0E6.toInt())
            }
            3 -> { // 橢圓形的三層拱門
                val cx = pathX(mid) + 22f
                val cz = mid
                val gy = height(cx, cz)
                val trav = 0xFFE3D2AA.toInt()
                val dark = 0xFF8C7A5A.toInt()
                val rx = 13f; val rz = 10f
                var a = 0f
                while (a < 360f) {
                    val ar = Math.toRadians(a.toDouble())
                    val px = cx + (cos(ar) * rx).toFloat()
                    val pz = cz + (sin(ar) * rz).toFloat()
                    val tiers = if (a in 200f..320f) 2 else 3
                    for (t in 0 until tiers) {
                        val y = gy + 1.4f + t * 2.8f
                        b.box(tf(px, y, pz, 0.7f, 2.8f, 0.9f, ry = -a), trav)
                        b.box(tf(px, y + 1.25f, pz, 2.4f, 0.4f, 0.95f, ry = -a + 90f), trav)
                        b.box(tf(px, y - 0.2f, pz, 1.4f, 2.2f, 0.4f, ry = -a + 90f), dark)
                    }
                    a += 12f
                }
                b.cylinder(tf(cx, gy + 0.1f, cz, rx * 1.7f, 0.2f, rz * 1.7f), 0xFFD9C48F.toInt(), 20)
                cols.add(Collider(cx, cz, 11f))
            }
            4 -> { // 白色大圓頂、四座尖塔、長長的倒影水池
                val x = pathX(zn.z1) - 22f
                val z = zn.z1 - 6f
                val gy = height(x, z)
                val marble = 0xFFF7F3EC.toInt()
                b.box(tf(x, gy + 0.6f, z, 22f, 1.2f, 22f), 0xFFE9E1D3.toInt())
                b.box(tf(x, gy + 4.4f, z, 11f, 6.4f, 11f), marble)
                b.box(tf(x + 5.51f, gy + 4f, z, 0.1f, 4.6f, 3f), 0xFFC9BFAE.toInt())
                b.cylinder(tf(x, gy + 8.4f, z, 6.4f, 1.6f, 6.4f), marble, 14)
                b.sphere(tf(x, gy + 11.4f, z, 8f, 7.6f, 8f), marble, 8, 14, bottom = 0xFFE5DED2.toInt())
                b.cone(tf(x, gy + 15.6f, z, 1.4f, 2.4f, 1.4f), 0xFFE8C66A.toInt(), 8)
                for (dx in listOf(-3.6f, 3.6f)) for (dz in listOf(-3.6f, 3.6f)) {
                    b.cylinder(tf(x + dx, gy + 8.4f, z + dz, 1.6f, 1.2f, 1.6f), marble, 8)
                    b.sphere(tf(x + dx, gy + 9.4f, z + dz, 1.8f, 1.8f, 1.8f), marble, 5, 8)
                }
                for (dx in listOf(-10f, 10f)) for (dz in listOf(-10f, 10f)) {
                    b.cylinder(tf(x + dx, gy + 6f, z + dz, 1.0f, 10f, 1.0f), marble, 8)
                    b.cylinder(tf(x + dx, gy + 7.5f, z + dz, 1.4f, 0.25f, 1.4f), 0xFFE5DED2.toInt(), 8)
                    b.sphere(tf(x + dx, gy + 11.4f, z + dz, 1.4f, 1.6f, 1.4f), marble, 5, 8)
                    cols.add(Collider(x + dx, z + dz, 0.8f))
                }
                cols.add(Collider(x, z, 8f))
                // 倒影水池（從小路通向陵墓）
                val pz = z
                var px = x + 13f
                while (px < pathX(pz) - 3f) {
                    b.box(tf(px, height(px, pz) + 0.05f, pz, 2.2f, 0.12f, 3.2f), 0xFF7EC8E3.toInt())
                    b.box(tf(px, height(px, pz) + 0.03f, pz, 2.2f, 0.1f, 4.4f), 0xFFE9E1D3.toInt())
                    if (((px * 10).toInt() / 44) % 2 == 0) for (sd in listOf(-3.4f, 3.4f)) cypress(b, cols, px, pz + sd, 0.7f)
                    px += 2.2f
                }
            }
            5 -> { // 階梯金字塔
                val x = pathX(mid) + 20f
                val z = mid
                val gy = height(x, z)
                val stone = 0xFFCFC1A0.toInt()
                for (k in 0 until 9) {
                    val w = 18f - k * 1.7f
                    b.box(tf(x, gy + 0.6f + k * 1.2f, z, w, 1.2f, w), if (k % 2 == 0) stone else shade(stone, 0.92f))
                }
                // 四面的中央階梯
                for (r in listOf(0f, 90f, 180f, 270f)) {
                    val rr = Math.toRadians(r.toDouble()).toFloat()
                    b.box(tf(x + sin(rr) * 6.2f, gy + 5.6f, z + cos(rr) * 6.2f, 3.2f, 0.6f, 15f, ry = r, rx = 51f), 0xFFB8A988.toInt())
                }
                b.box(tf(x, gy + 13f, z, 4.6f, 3f, 4.6f), 0xFFE0D3B4.toInt())
                b.box(tf(x - 2.31f, gy + 12.6f, z, 0.1f, 1.8f, 1.4f), 0xFF5A4A3A.toInt())
                b.box(tf(x, gy + 14.7f, z, 5.2f, 0.4f, 5.2f), stone)
                cols.add(Collider(x, z, 9f))
            }
            6 -> { // 山頂上張開雙臂的白色雕像
                val x = pathX(zn.z1) - 22f
                val z = zn.z1 + 2f
                val gy = height(x, z)
                b.sphere(tf(x, gy + 8f, z, 26f, 28f, 26f), 0xFF6E9A5E.toInt(), 8, 12, bottom = 0xFF4E7046.toInt())
                val top = gy + 21.6f
                val st = 0xFFF2EFE8.toInt()
                b.box(tf(x, top + 0.8f, z, 2.2f, 1.6f, 2.2f), 0xFFD9D3C6.toInt())
                b.cone(tf(x, top + 4.2f, z, 2.2f, 5.6f, 1.6f), st, 8)
                b.cylinder(tf(x, top + 6.6f, z, 0.9f, 1.6f, 0.8f), st, 8)
                b.box(tf(x, top + 6.9f, z, 9f, 0.6f, 0.7f), st)
                b.sphere(tf(x, top + 7.9f, z, 0.9f, 1.0f, 0.9f), st, 5, 8)
                cols.add(Collider(x, z, 12f))
                // 海邊沙灘
                var sz = zn.z0
                while (sz < zn.z1) {
                    val bx = pathX(sz) + 26f
                    b.box(tf(bx, height(bx, sz) + 0.06f, sz, 10f, 0.1f, 2.4f), 0xFFF2DDB0.toInt())
                    b.box(tf(bx + 9f, height(bx, sz) + 0.04f, sz, 10f, 0.1f, 2.4f), 0xFF5FB8D8.toInt())
                    sz += 2.2f
                }
            }
            else -> Unit
        }
    }
}

// ─────────────────────────── 畫面 ───────────────────────────

@Composable
fun WorldScreen(
    app: AppState,
    refresh: Int,
    onHome: () -> Unit,
    onList: () -> Unit,
    onPlay: (Int, Int) -> Unit,
) {
    val world = app.world
    var tick by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var toast by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(refresh) { world.refresh() }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) { world.staticMesh() }
        ready = true
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(0.05f)
                last = t
                world.update(dt, size.width, size.height)
                tick++
            }
        }
    }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2400); toast = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(SKY))
            .onSizeChanged { size = it },
    ) {
        if (ready) {
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        setRenderer(WorldRenderer({ world.staticMesh() }, listOf(world.hero, world.pet), { world.frame }))
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text("世界載入中…", color = C.Ink, fontSize = s(22), style = BaseText, modifier = Modifier.align(Alignment.Center))
        }
        // 在空白處左右滑動：轉動鏡頭
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dx -> world.camYaw -= dx * 0.005f }
                },
        )

        // 關卡和章節標籤
        val density = LocalDensity.current
        world.labels.takeIf { tick >= 0 }.orEmpty().forEach { l ->
            val n = l.node
            val g = l.gate
            if (n != null) {
                val wPx = with(density) { 96.dp.toPx() }
                val hPx = with(density) { 96.dp.toPx() }
                NodeLabel(
                    n, world.stars.getOrElse(n.index) { 0 }, world.unlocked.getOrElse(n.index) { false },
                    Modifier
                        .offset { IntOffset((l.x - wPx / 2).roundToInt(), (l.y - hPx).roundToInt()) }
                        .size(96.dp)
                        .graphicsLayer {
                            scaleX = l.scale; scaleY = l.scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                ) {
                    if (world.unlocked.getOrElse(n.index) { false }) {
                        world.walkTo(n) { onPlay(n.ci, n.li) }
                    } else {
                        toast = "要先完成前一關，才能挑戰這一關喔！"
                    }
                }
            } else if (g != null) {
                val wPx = with(density) { 220.dp.toPx() }
                val hPx = with(density) { 44.dp.toPx() }
                Box(
                    Modifier
                        .offset { IntOffset((l.x - wPx / 2).roundToInt(), (l.y - hPx).roundToInt()) }
                        .size(220.dp, 44.dp)
                        .graphicsLayer {
                            scaleX = l.scale; scaleY = l.scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text(
                        "${g.chapter.emoji} ${g.chapter.title}",
                        color = C.Chalk, fontSize = s(20), style = BaseText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(C.Board)
                            .border(3.dp, C.Frame, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // 上方：白色小牌子 + 章節快速前往
        Column(Modifier.fillMaxWidth().padding(horizontal = d(18), vertical = d(12)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoundChip(R.drawable.ic_home, onHome)
                val total = remember(refresh) { app.progress.total(app.content) }
                StarChip(total)
                Spacer(Modifier.weight(1f))
                val goNext = {
                    val t = world.nextTarget()
                    if (t == null) toast = "全部關卡都過關了！" else world.walkTo(t) { onPlay(t.ci, t.li) }
                }
                if (isNarrow()) RoundChip(R.drawable.ic_compass, goNext)
                else Chip(onClick = goNext) { Icon24(R.drawable.ic_compass, d(26)); ZText("下一關", size = s(17)) }
                RoundChip(if (app.sound.musicOn) R.drawable.ic_music else R.drawable.ic_music_off) { app.sound.toggleMusic() }
                RoundChip(R.drawable.ic_list, onList)
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                app.content.ofGrade(app.grade).forEach { (ci, ch) ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(C.Line)
                            .clickable { world.chapterTarget(ci)?.let { world.walkTo(it, null) } }
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(C.Tags[ci % 4])
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(ch.emoji, fontSize = s(16))
                        ZText(ch.short, size = s(15))
                    }
                }
            }
        }

        toast?.let {
            ZText(
                it, size = s(19), color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(24.dp))
                    .background(C.Ink.copy(alpha = 0.88f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        // 左下：搖桿
        Joystick(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, bottom = 24.dp),
        ) { x, y -> world.joyX = x; world.joyY = y }

        // 右下：跳躍
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 40.dp)
                .size(d(84))
                .raised(C.Sun, C.TagShadow, CircleShape, 6.dp) { world.jump() },
            contentAlignment = Alignment.Center,
        ) { Icon24(R.drawable.ic_jump, d(42)) }

        // 下方中間：走到台座旁邊時出現「開始挑戰」
        val near = world.nearNode.takeIf { tick >= 0 && !world.autoWalking }
        if (near != null) {
            val ok = world.unlocked.getOrElse(near.index) { false }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp),
            ) {
                if (ok) {
                    BigBtn("第 ${near.number} 關 ${near.level.title}", C.Red, icon = R.drawable.ic_play, size = s(22)) {
                        onPlay(near.ci, near.li)
                    }
                } else {
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(C.Ink.copy(alpha = 0.85f)).padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(d(30)).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Icon24(R.drawable.ic_lock, d(20)) }
                        ZText("要先完成前一關才能挑戰", size = s(18), color = Color.White)
                    }
                }
            }
        }
    }
}

/** 虛擬搖桿：往上推是往前走 */
@Composable
private fun Joystick(modifier: Modifier, onMove: (Float, Float) -> Unit) {
    val density = LocalDensity.current
    val boxDp = d(150)
    val radius = with(density) { (boxDp.value * 0.36f).dp.toPx() }
    val half = with(density) { boxDp.toPx() / 2f }
    var knob by remember { mutableStateOf(Offset.Zero) }
    fun set(v: Offset) {
        val len = v.getDistance()
        val c = if (len > radius) v * (radius / len) else v
        knob = c
        onMove(c.x / radius, -c.y / radius)
    }
    Box(
        modifier
            .size(boxDp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.3f))
            .border(3.dp, Color.White.copy(alpha = 0.75f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> set(o - Offset(half, half)) },
                    onDragEnd = { knob = Offset.Zero; onMove(0f, 0f) },
                    onDragCancel = { knob = Offset.Zero; onMove(0f, 0f) },
                    onDrag = { change, drag -> change.consume(); set(knob + drag) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(d(64))
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.92f)),
        )
    }
}

@Composable
private fun NodeLabel(n: WorldNode, stars: Int, unlocked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(C.Line)
                .padding(bottom = 3.dp)
                .clip(CircleShape)
                .background(if (unlocked) C.Tags[n.li % 4] else Color(0xFFD8C7A8)),
            contentAlignment = Alignment.Center,
        ) {
            if (unlocked) Text("${n.number}", color = C.Ink, fontSize = 21.sp, style = BaseText)
            else Icon24(R.drawable.ic_lock, 22.dp)
        }
        if (stars > 0) Stars(stars, 14.sp)
        Text(
            n.level.title, color = C.Ink, fontSize = 13.sp, style = BaseText, maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
