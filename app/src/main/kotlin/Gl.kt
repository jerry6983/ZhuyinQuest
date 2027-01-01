package com.xiaobenzhang.zhuyin

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 簡單的低多邊形 3D 引擎（OpenGL ES 2.0）。
 * 每個頂點：位置(3) + 法線(3) + 顏色(3)，平面著色，卡通風格。
 */
class MeshBuilder {
    var data = FloatArray(9 * 3 * 4096)
        private set
    var size = 0
        private set

    private var m = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var r = 1f
    private var g = 1f
    private var b = 1f
    private var r2 = 1f
    private var g2 = 1f
    private var b2 = 1f
    private var grad = false
    private val cx = FloatArray(4)
    private val a = FloatArray(4)
    private val bb = FloatArray(4)
    private val c = FloatArray(4)
    private val tmp = FloatArray(4)

    /** 之後加入的形狀都套用這個變換和顏色 */
    fun begin(transform: FloatArray, color: Int, bottom: Int? = null) {
        m = transform
        r = ((color shr 16) and 0xFF) / 255f
        g = ((color shr 8) and 0xFF) / 255f
        b = (color and 0xFF) / 255f
        grad = bottom != null
        if (bottom != null) {
            r2 = ((bottom shr 16) and 0xFF) / 255f
            g2 = ((bottom shr 8) and 0xFF) / 255f
            b2 = (bottom and 0xFF) / 255f
        }
        tmp[0] = 0f; tmp[1] = 0f; tmp[2] = 0f; tmp[3] = 1f
        Matrix.multiplyMV(cx, 0, m, 0, tmp, 0)
    }

    private fun xf(x: Float, y: Float, z: Float, out: FloatArray) {
        tmp[0] = x; tmp[1] = y; tmp[2] = z; tmp[3] = 1f
        Matrix.multiplyMV(out, 0, m, 0, tmp, 0)
    }

    fun tri(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float) {
        xf(x1, y1, z1, a); xf(x2, y2, z2, bb); xf(x3, y3, z3, c)
        val ux = bb[0] - a[0]; val uy = bb[1] - a[1]; val uz = bb[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len < 1e-8f) return
        nx /= len; ny /= len; nz /= len
        // 法線朝外：和「形狀中心 → 三角形中心」同方向
        val mx = (a[0] + bb[0] + c[0]) / 3f - cx[0]
        val my = (a[1] + bb[1] + c[1]) / 3f - cx[1]
        val mz = (a[2] + bb[2] + c[2]) / 3f - cx[2]
        if (nx * mx + ny * my + nz * mz < 0f) { nx = -nx; ny = -ny; nz = -nz }
        if (size + 27 > data.size) data = data.copyOf(data.size * 2)
        val ly = floatArrayOf(y1, y2, y3)
        var k = 0
        for (p in arrayOf(a, bb, c)) {
            data[size++] = p[0]; data[size++] = p[1]; data[size++] = p[2]
            data[size++] = nx; data[size++] = ny; data[size++] = nz
            if (grad) {
                val t = (ly[k] + 0.5f).coerceIn(0f, 1f)
                data[size++] = r2 + (r - r2) * t; data[size++] = g2 + (g - g2) * t; data[size++] = b2 + (b - b2) * t
            } else {
                data[size++] = r; data[size++] = g; data[size++] = b
            }
            k++
        }
    }

    /** 直接用世界座標、每個頂點各自的顏色（地形用），法線一律朝上 */
    fun triC(
        x1: Float, y1: Float, z1: Float, c1: Int,
        x2: Float, y2: Float, z2: Float, c2: Int,
        x3: Float, y3: Float, z3: Float, c3: Int,
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len < 1e-8f) return
        nx /= len; ny /= len; nz /= len
        if (ny < 0f) { nx = -nx; ny = -ny; nz = -nz }
        if (size + 27 > data.size) data = data.copyOf(data.size * 2)
        fun put(x: Float, y: Float, z: Float, col: Int) {
            data[size++] = x; data[size++] = y; data[size++] = z
            data[size++] = nx; data[size++] = ny; data[size++] = nz
            data[size++] = ((col shr 16) and 0xFF) / 255f
            data[size++] = ((col shr 8) and 0xFF) / 255f
            data[size++] = (col and 0xFF) / 255f
        }
        put(x1, y1, z1, c1); put(x2, y2, z2, c2); put(x3, y3, z3, c3)
    }

    private fun quad(p: FloatArray, q: FloatArray, s: FloatArray, t: FloatArray) {
        tri(p[0], p[1], p[2], q[0], q[1], q[2], s[0], s[1], s[2])
        tri(p[0], p[1], p[2], s[0], s[1], s[2], t[0], t[1], t[2])
    }

    /** 1×1×1 的方塊，中心在原點 */
    fun box(transform: FloatArray, color: Int) {
        begin(transform, color)
        val h = 0.5f
        val v = Array(8) { i -> floatArrayOf(if (i and 1 == 0) -h else h, if (i and 2 == 0) -h else h, if (i and 4 == 0) -h else h) }
        quad(v[0], v[1], v[3], v[2]); quad(v[4], v[5], v[7], v[6])
        quad(v[0], v[1], v[5], v[4]); quad(v[2], v[3], v[7], v[6])
        quad(v[0], v[2], v[6], v[4]); quad(v[1], v[3], v[7], v[5])
    }

    /** 半徑 0.5、高 1 的圓柱（y 從 -0.5 到 0.5） */
    fun cylinder(transform: FloatArray, color: Int, seg: Int = 10, bottom: Int? = null) {
        begin(transform, color, bottom)
        for (i in 0 until seg) {
            val a0 = (i * 2.0 * Math.PI / seg).toFloat(); val a1 = ((i + 1) * 2.0 * Math.PI / seg).toFloat()
            val x0 = 0.5f * cos(a0); val z0 = 0.5f * sin(a0); val x1 = 0.5f * cos(a1); val z1 = 0.5f * sin(a1)
            tri(x0, -0.5f, z0, x1, -0.5f, z1, x1, 0.5f, z1)
            tri(x0, -0.5f, z0, x1, 0.5f, z1, x0, 0.5f, z0)
            tri(0f, 0.5f, 0f, x0, 0.5f, z0, x1, 0.5f, z1)
            tri(0f, -0.5f, 0f, x1, -0.5f, z1, x0, -0.5f, z0)
        }
    }

    /** 底半徑 0.5、高 1 的圓錐，尖端朝上 */
    fun cone(transform: FloatArray, color: Int, seg: Int = 10, bottom: Int? = null) {
        begin(transform, color, bottom)
        for (i in 0 until seg) {
            val a0 = (i * 2.0 * Math.PI / seg).toFloat(); val a1 = ((i + 1) * 2.0 * Math.PI / seg).toFloat()
            val x0 = 0.5f * cos(a0); val z0 = 0.5f * sin(a0); val x1 = 0.5f * cos(a1); val z1 = 0.5f * sin(a1)
            tri(0f, 0.5f, 0f, x0, -0.5f, z0, x1, -0.5f, z1)
            tri(0f, -0.5f, 0f, x1, -0.5f, z1, x0, -0.5f, z0)
        }
    }

    /** 直徑 1 的球 */
    fun sphere(transform: FloatArray, color: Int, lat: Int = 7, lon: Int = 10, bottom: Int? = null) {
        begin(transform, color, bottom)
        fun p(i: Int, j: Int): FloatArray {
            val th = (i * Math.PI / lat).toFloat(); val ph = (j * 2.0 * Math.PI / lon).toFloat()
            return floatArrayOf(0.5f * sin(th) * cos(ph), 0.5f * cos(th), 0.5f * sin(th) * sin(ph))
        }
        for (i in 0 until lat) for (j in 0 until lon) {
            val p00 = p(i, j); val p01 = p(i, j + 1); val p10 = p(i + 1, j); val p11 = p(i + 1, j + 1)
            if (i != 0) tri(p00[0], p00[1], p00[2], p01[0], p01[1], p01[2], p11[0], p11[1], p11[2])
            if (i != lat - 1) tri(p00[0], p00[1], p00[2], p11[0], p11[1], p11[2], p10[0], p10[1], p10[2])
        }
    }

    /** 寶石（八面體） */
    fun gem(transform: FloatArray, color: Int) = sphere(transform, color, 2, 4)
}

/** 建立變換矩陣：位移 → 旋轉(y,x,z 度) → 縮放 */
fun tf(
    x: Float, y: Float, z: Float,
    sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
    ry: Float = 0f, rx: Float = 0f, rz: Float = 0f,
): FloatArray {
    val m = FloatArray(16)
    Matrix.setIdentityM(m, 0)
    Matrix.translateM(m, 0, x, y, z)
    if (ry != 0f) Matrix.rotateM(m, 0, ry, 0f, 1f, 0f)
    if (rx != 0f) Matrix.rotateM(m, 0, rx, 1f, 0f, 0f)
    if (rz != 0f) Matrix.rotateM(m, 0, rz, 0f, 0f, 1f)
    Matrix.scaleM(m, 0, sx, sy, sz)
    return m
}

/** 上傳到顯示卡的網格 */
class GpuMesh(data: FloatArray, size: Int) {
    private val vbo: Int
    private val count = size / 9

    init {
        val fb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data, 0, size).position(0)
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vbo = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, size * 4, fb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun draw(p: Program) {
        if (count == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glEnableVertexAttribArray(p.aPos)
        GLES20.glEnableVertexAttribArray(p.aNor)
        GLES20.glEnableVertexAttribArray(p.aCol)
        GLES20.glVertexAttribPointer(p.aPos, 3, GLES20.GL_FLOAT, false, 36, 0)
        GLES20.glVertexAttribPointer(p.aNor, 3, GLES20.GL_FLOAT, false, 36, 12)
        GLES20.glVertexAttribPointer(p.aCol, 3, GLES20.GL_FLOAT, false, 36, 24)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        GLES20.glDisableVertexAttribArray(p.aPos)
        GLES20.glDisableVertexAttribArray(p.aNor)
        GLES20.glDisableVertexAttribArray(p.aCol)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    companion object {
        fun of(b: MeshBuilder) = GpuMesh(b.data, b.size)
    }
}

class Program {
    val id: Int
    val aPos: Int
    val aNor: Int
    val aCol: Int
    val uMvp: Int
    val uModel: Int
    val uTint: Int
    val uFog: Int

    init {
        val vs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNor;
            attribute vec3 aCol;
            varying vec3 vNor;
            varying vec3 vCol;
            varying float vDist;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vNor = (uModel * vec4(aNor, 0.0)).xyz;
                vCol = aCol;
                vDist = gl_Position.w;
            }
        """.trimIndent()
        val fs = """
            precision mediump float;
            uniform vec3 uTint;
            uniform vec3 uFog;
            varying vec3 vNor;
            varying vec3 vCol;
            varying float vDist;
            void main() {
                vec3 n = normalize(vNor);
                vec3 l = normalize(vec3(0.55, 0.75, -0.40));
                float d = dot(n, l);
                float diff = smoothstep(-0.05, 0.55, d);
                vec3 sunCol = vec3(1.0, 0.93, 0.78);
                vec3 skyAmb = vec3(0.60, 0.72, 0.88);
                vec3 gndAmb = vec3(0.62, 0.55, 0.42);
                vec3 amb = mix(gndAmb, skyAmb, n.y * 0.5 + 0.5);
                vec3 col = vCol * uTint * (amb * 0.62 + sunCol * diff * 0.58);
                col = pow(col, vec3(0.92));
                float f = 1.0 - exp(-max(vDist - 22.0, 0.0) * 0.013);
                gl_FragColor = vec4(mix(col, uFog, f * 0.88), 1.0);
            }
        """.trimIndent()
        id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, compile(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(id, compile(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(id)
        aPos = GLES20.glGetAttribLocation(id, "aPos")
        aNor = GLES20.glGetAttribLocation(id, "aNor")
        aCol = GLES20.glGetAttribLocation(id, "aCol")
        uMvp = GLES20.glGetUniformLocation(id, "uMvp")
        uModel = GLES20.glGetUniformLocation(id, "uModel")
        uTint = GLES20.glGetUniformLocation(id, "uTint")
        uFog = GLES20.glGetUniformLocation(id, "uFog")
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) android.util.Log.e("ZhuyinGL", GLES20.glGetShaderInfoLog(s))
        return s
    }
}

/** 天空漸層：畫一個鋪滿畫面的四邊形 */
class SkyProgram {
    val id: Int
    private val aPos: Int
    private val buf = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
    }

    init {
        val vs = """
            attribute vec2 aPos;
            varying float vY;
            void main() { vY = aPos.y * 0.5 + 0.5; gl_Position = vec4(aPos, 0.999, 1.0); }
        """.trimIndent()
        val fs = """
            precision mediump float;
            varying float vY;
            void main() {
                vec3 horizon = vec3(1.0, 0.94, 0.84);
                vec3 mid = vec3(0.74, 0.87, 0.97);
                vec3 top = vec3(0.42, 0.66, 0.93);
                vec3 c = vY < 0.55 ? mix(horizon, mid, smoothstep(0.30, 0.55, vY)) : mix(mid, top, smoothstep(0.55, 1.0, vY));
                gl_FragColor = vec4(c, 1.0);
            }
        """.trimIndent()
        id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, compileShader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(id, compileShader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(id)
        aPos = GLES20.glGetAttribLocation(id, "aPos")
    }

    fun draw() {
        GLES20.glUseProgram(id)
        GLES20.glDepthMask(false)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 8, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDepthMask(true)
    }
}

fun compileShader(type: Int, src: String): Int {
    val s = GLES20.glCreateShader(type)
    GLES20.glShaderSource(s, src)
    GLES20.glCompileShader(s)
    val ok = IntArray(1)
    GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
    if (ok[0] == 0) android.util.Log.e("ZhuyinGL", GLES20.glGetShaderInfoLog(s))
    return s
}

/** 一個會動的物件：用哪個基本形狀、變換、顏色 */
class Part(val kind: Int, val model: FloatArray, val color: Int) {
    companion object {
        const val BOX = 0
        const val SPHERE = 1
        const val CYLINDER = 2
        const val CONE = 3
        const val GEM = 4
    }
}

/** 一個角色這一刻的位置和第幾格動作 */
class Actor(val data: ActorData, val model: FloatArray, val frame: Int)

/** 主執行緒算好的一個畫面 */
class Frame(val eye: FloatArray, val center: FloatArray, val parts: List<Part>, val actors: List<Actor>)

/** 地圖上的 3D 角色，每一格動作的頂點都先算好：柴柴 = assets/shiba.bin（tools/shiba3d/bake_pet.py）、小主角 = assets/hero.bin（tools/chars3d/bake_hero.py） */
class ActorData(private val bytes: ByteArray) {
    private val head = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    private val verts = head.getInt(0)
    private val tris = head.getInt(4)
    val runFrames = head.getInt(8)
    val idleFrames = head.getInt(12)
    val runTime = head.getFloat(16)
    val idleTime = head.getFloat(20)
    /** 頂點存成整數，乘上這個才是公尺 */
    val scale = head.getFloat(24)
    /** 小主角多存了一格「跳起來」 */
    val jumpFrame = runFrames + idleFrames
    private val colors = 28
    private val indices = colors + verts * 4
    private val frames = indices + tris * 6 + (if (tris % 2 == 1) 2 else 0)
    private val ids = IntArray(2)

    fun upload() {
        fun direct(from: Int, size: Int) = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).apply { put(bytes, from, size); position(0) }
        GLES20.glGenBuffers(2, ids, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, bytes.size, direct(0, bytes.size), GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ids[1])
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, tris * 6, direct(indices, tris * 6), GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun draw(p: Program, frame: Int) {
        val at = frames + frame * verts * 12
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ids[1])
        GLES20.glEnableVertexAttribArray(p.aPos)
        GLES20.glEnableVertexAttribArray(p.aNor)
        GLES20.glEnableVertexAttribArray(p.aCol)
        GLES20.glVertexAttribPointer(p.aPos, 3, GLES20.GL_SHORT, false, 8, at)
        GLES20.glVertexAttribPointer(p.aNor, 3, GLES20.GL_BYTE, true, 4, at + verts * 8)
        GLES20.glVertexAttribPointer(p.aCol, 3, GLES20.GL_UNSIGNED_BYTE, true, 4, colors)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, tris * 3, GLES20.GL_UNSIGNED_SHORT, 0)
        GLES20.glDisableVertexAttribArray(p.aPos)
        GLES20.glDisableVertexAttribArray(p.aNor)
        GLES20.glDisableVertexAttribArray(p.aCol)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }
}

const val SKY = 0xFFFFF0D6.toInt()  // 地平線的暖色（霧也用這個顏色）
const val CAM_FOV = 55f
const val CAM_NEAR = 0.5f
const val CAM_FAR = 260f

class WorldRenderer(private val staticMesh: () -> MeshBuilder, private val actors: List<ActorData>, private val frame: () -> Frame?) : GLSurfaceView.Renderer {
    private lateinit var prog: Program
    private lateinit var sky: SkyProgram
    private var world: GpuMesh? = null
    private val shapes = arrayOfNulls<GpuMesh>(5)
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val mvp = FloatArray(16)
    private val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val skyR = ((SKY shr 16) and 0xFF) / 255f
    private val skyG = ((SKY shr 8) and 0xFF) / 255f
    private val skyB = (SKY and 0xFF) / 255f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog = Program()
        sky = SkyProgram()
        world = GpuMesh.of(staticMesh())
        actors.forEach { it.upload() }
        val one = tf(0f, 0f, 0f)
        shapes[Part.BOX] = GpuMesh.of(MeshBuilder().apply { box(one, -1) })
        shapes[Part.SPHERE] = GpuMesh.of(MeshBuilder().apply { sphere(one, -1, 8, 12) })
        shapes[Part.CYLINDER] = GpuMesh.of(MeshBuilder().apply { cylinder(one, -1, 12) })
        shapes[Part.CONE] = GpuMesh.of(MeshBuilder().apply { cone(one, -1, 12) })
        shapes[Part.GEM] = GpuMesh.of(MeshBuilder().apply { gem(one, -1) })
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glClearColor(skyR, skyG, skyB, 1f)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(proj, 0, CAM_FOV, width.toFloat() / height.coerceAtLeast(1), CAM_NEAR, CAM_FAR)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        sky.draw()
        val f = frame() ?: return
        Matrix.setLookAtM(view, 0, f.eye[0], f.eye[1], f.eye[2], f.center[0], f.center[1], f.center[2], 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        GLES20.glUseProgram(prog.id)
        GLES20.glUniform3f(prog.uFog, skyR, skyG, skyB)

        GLES20.glUniformMatrix4fv(prog.uMvp, 1, false, vp, 0)
        GLES20.glUniformMatrix4fv(prog.uModel, 1, false, identity, 0)
        GLES20.glUniform3f(prog.uTint, 1f, 1f, 1f)
        world?.draw(prog)

        for (p in f.parts) {
            Matrix.multiplyMM(mvp, 0, vp, 0, p.model, 0)
            GLES20.glUniformMatrix4fv(prog.uMvp, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModel, 1, false, p.model, 0)
            GLES20.glUniform3f(
                prog.uTint,
                ((p.color shr 16) and 0xFF) / 255f, ((p.color shr 8) and 0xFF) / 255f, (p.color and 0xFF) / 255f,
            )
            shapes[p.kind]?.draw(prog)
        }

        GLES20.glUniform3f(prog.uTint, 1f, 1f, 1f)
        for (a in f.actors) {
            // 縮放只乘在位置上；法線用沒有縮放的矩陣，不然手機的低精度會算壞
            Matrix.multiplyMM(mvp, 0, vp, 0, a.model, 0)
            Matrix.scaleM(mvp, 0, a.data.scale, a.data.scale, a.data.scale)
            GLES20.glUniformMatrix4fv(prog.uMvp, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModel, 1, false, a.model, 0)
            a.data.draw(prog, a.frame)
        }
    }
}
