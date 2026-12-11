package com.blinkbox.tv.spider

import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 识别带防篡改逻辑的 JAR。
 *
 * 这类 JAR 的 `com.github.catvod.spider.Init.init(Context)` 会校验宿主包名，
 * 不在白名单时直接 `Process.killProcess`，因此不能按普通 JAR 调用 init，
 * 必须先走 `Init.get()` + 字段注入。判定依据来自 JAR 内 DEX：
 *
 * 1. 存在 `com.github.catvod.spider.Init` 类；
 * 2. 该 JAR（或其 Init 类）引用了 `android.os.Process.killProcess`；
 * 3. 若 Init 的 `init` 方法里已包含当前包名（明文或 AES 密文），视为已放行，按普通 JAR 处理。
 */
object ProtectedJar {

    private const val TAG = "ProtectedJar"
    private const val BUFFER_SIZE = 8192
    private val DEX_MAGIC = byteArrayOf('d'.code.toByte(), 'e'.code.toByte(), 'x'.code.toByte())

    private val cache = ConcurrentHashMap<String, Boolean>()

    /**
     * @param file   JAR / DEX 文件
     * @param key    缓存键，通常传 JAR 的 sha；为空时按绝对路径
     */
    fun check(file: File, key: String = ""): Boolean {
        if (!file.isFile) return false
        val cacheKey = "${key.ifBlank { file.absolutePath }}:${file.length()}"
        cache[cacheKey]?.let { return it }
        val start = System.currentTimeMillis()
        val result = scan(file, file.absolutePath)
        cache[cacheKey] = result
        Log.i(TAG, "扫描 ${file.name}：protected=$result，耗时 ${System.currentTimeMillis() - start}ms")
        return result
    }

    private fun scan(file: File, packageName: String): Boolean = runCatching {
        if (isDexFile(file)) {
            return@runCatching FileInputStream(file).use { checkDex(readBytes(it), packageName) }
        }
        var hit = false
        ZipFile(file).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements() && !hit) {
                val entry: ZipEntry = entries.nextElement()
                if (!entry.name.endsWith(".dex")) continue
                zip.getInputStream(entry).use { input ->
                    hit = checkDex(readBytes(input), packageName)
                }
            }
        }
        hit
    }.getOrElse { error ->
        Log.w(TAG, "扫描 ${file.name} 失败：${error.message}")
        false
    }

    private fun checkDex(data: ByteArray, packageName: String): Boolean {
        if (data.size < 112 || !startsWith(data, DEX_MAGIC)) return false
        return runCatching { Dex(data, packageName).isProtected() }.getOrDefault(false)
    }

    private fun isDexFile(file: File): Boolean = runCatching {
        FileInputStream(file).use { input ->
            val magic = ByteArray(DEX_MAGIC.size)
            input.read(magic) == magic.size && startsWith(magic, DEX_MAGIC)
        }
    }.getOrDefault(false)

    private fun startsWith(data: ByteArray, pattern: ByteArray): Boolean {
        if (data.size < pattern.size) return false
        for (i in pattern.indices) {
            if (data[i] != pattern[i]) return false
        }
        return true
    }

    private fun readBytes(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val len = input.read(buffer)
            if (len < 0) break
            out.write(buffer, 0, len)
        }
        return out.toByteArray()
    }

    /** 极简 DEX 解析：只读取字符串表、类型表、方法表和类定义表。 */
    private class Dex(private val data: ByteArray, private val packageName: String) {

        private val stringIdsSize = uint(0x38)
        private val stringIdsOff = uint(0x3c)
        private val typeIdsSize = uint(0x40)
        private val typeIdsOff = uint(0x44)
        private val methodIdsSize = uint(0x58)
        private val methodIdsOff = uint(0x5c)
        private val classDefsSize = uint(0x60)
        private val classDefsOff = uint(0x64)

        private val whitelist = Whitelist(packageName)

        fun isProtected(): Boolean {
            var hasInit = false
            var hasKillProcess = false
            var checkedWhitelist = false
            for (i in 0 until classDefsSize) {
                val off = classDefsOff + i * CLASS_DEF_SIZE
                val desc = typeDesc(uint(off))
                if (!desc.startsWith(INIT_DESC_PREFIX)) continue
                hasInit = hasInit || desc == INIT_DESC
                val classDataOff = uint(off + 24)
                if (classDataOff <= 0) continue
                if (desc == INIT_DESC) {
                    checkedWhitelist = true
                    if (scanInitWhitelist(classDataOff)) return false
                }
                hasKillProcess = hasKillProcess || scanKillProcess(classDataOff)
                if (hasInit && hasKillProcess && checkedWhitelist) return true
            }
            return hasInit && hasKillProcess
        }

        private fun scanInitWhitelist(off: Int): Boolean {
            val cursor = intArrayOf(off)
            val staticFields = uleb(cursor)
            val instanceFields = uleb(cursor)
            val directMethods = uleb(cursor)
            val virtualMethods = uleb(cursor)
            skipFields(cursor, staticFields + instanceFields)
            return scanInitMethods(cursor, directMethods) || scanInitMethods(cursor, virtualMethods)
        }

        private fun scanInitMethods(cursor: IntArray, count: Int): Boolean {
            var methodIdx = 0
            repeat(count) {
                methodIdx += uleb(cursor)
                uleb(cursor)
                val codeOff = uleb(cursor)
                if (codeOff > 0 && methodIdx < methodIdsSize &&
                    methodName(methodIdx) == "init" && scanWhitelist(codeOff)
                ) {
                    return true
                }
            }
            return false
        }

        private fun scanKillProcess(off: Int): Boolean {
            val cursor = intArrayOf(off)
            val staticFields = uleb(cursor)
            val instanceFields = uleb(cursor)
            val directMethods = uleb(cursor)
            val virtualMethods = uleb(cursor)
            skipFields(cursor, staticFields + instanceFields)
            return scanKillMethods(cursor, directMethods) || scanKillMethods(cursor, virtualMethods)
        }

        private fun scanKillMethods(cursor: IntArray, count: Int): Boolean {
            repeat(count) {
                uleb(cursor)
                uleb(cursor)
                val codeOff = uleb(cursor)
                if (codeOff > 0 && scanKillProcessCode(codeOff)) return true
            }
            return false
        }

        /** 在 init 方法字节码里找 const-string / const-string/jumbo 的白名单常量。 */
        private fun scanWhitelist(codeOff: Int): Boolean {
            val end = codeOff + 16 + uint(codeOff + 12) * 2
            var off = codeOff + 16
            while (off + 1 < end && off + 1 < data.size) {
                val op = data[off].toInt() and 0xff
                if (op == 0x1a && off + 3 < end && whitelist.contains(string(ushort(off + 2)))) {
                    return true
                }
                if (op == 0x1b && off + 5 < end && whitelist.contains(string(uint(off + 2)))) {
                    return true
                }
                off += 2
            }
            return false
        }

        private fun scanKillProcessCode(codeOff: Int): Boolean {
            val end = codeOff + 16 + uint(codeOff + 12) * 2
            var off = codeOff + 16
            while (off + 3 < end && off + 3 < data.size) {
                val op = data[off].toInt() and 0xff
                if (op in 0x6e..0x72 && isKillProcess(ushort(off + 2))) return true
                off += 2
            }
            return false
        }

        private fun skipFields(cursor: IntArray, count: Int) {
            repeat(count) {
                uleb(cursor)
                uleb(cursor)
            }
        }

        private fun isKillProcess(methodIdx: Int): Boolean {
            if (methodIdx < 0 || methodIdx >= methodIdsSize) return false
            return methodClass(methodIdx) == "Landroid/os/Process;" && methodName(methodIdx) == "killProcess"
        }

        private fun methodClass(methodIdx: Int): String = typeDesc(ushort(methodIdsOff + methodIdx * 8))

        private fun methodName(methodIdx: Int): String = string(uint(methodIdsOff + methodIdx * 8 + 4))

        private fun typeDesc(typeIdx: Int): String {
            if (typeIdx < 0 || typeIdx >= typeIdsSize) return ""
            return string(uint(typeIdsOff + typeIdx * 4))
        }

        private fun string(stringIdx: Int): String {
            if (stringIdx < 0 || stringIdx >= stringIdsSize) return ""
            val cursor = intArrayOf(uint(stringIdsOff + stringIdx * 4))
            uleb(cursor)
            val start = cursor[0]
            if (start < 0 || start >= data.size) return ""
            var end = start
            while (end < data.size && data[end].toInt() != 0) end++
            return runCatching { String(data, start, end - start, Charsets.UTF_8) }.getOrDefault("")
        }

        private fun uleb(cursor: IntArray): Int {
            var result = 0
            var shift = 0
            while (cursor[0] < data.size) {
                val b = data[cursor[0]++].toInt() and 0xff
                result = result or ((b and 0x7f) shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
            }
            return result
        }

        private fun ushort(off: Int): Int {
            if (off < 0 || off + 1 >= data.size) return 0
            return (data[off].toInt() and 0xff) or ((data[off + 1].toInt() and 0xff) shl 8)
        }

        private fun uint(off: Int): Int {
            if (off < 0 || off + 3 >= data.size) return 0
            return (data[off].toInt() and 0xff) or
                ((data[off + 1].toInt() and 0xff) shl 8) or
                ((data[off + 2].toInt() and 0xff) shl 16) or
                ((data[off + 3].toInt() and 0xff) shl 24)
        }
    }

    /** Init 里写死的包名白名单，支持明文逗号串和 AES 密文。 */
    private class Whitelist(private val packageName: String) {

        fun contains(value: String): Boolean {
            if (packageName.isEmpty() || value.isEmpty()) return false
            if (packageName == value || containsItem(value)) return true
            return containsItem(decrypt(value))
        }

        private fun containsItem(text: String): Boolean {
            if (text.isEmpty()) return false
            var start = 0
            while (start <= text.length) {
                val end = text.indexOf(',', start).let { if (it < 0) text.length else it }
                if (packageName == text.substring(start, end).trim()) return true
                start = end + 1
            }
            return false
        }

        private fun decrypt(value: String): String {
            if (!isCipherText(value)) return ""
            return runCatching {
                val key = AES_KEY.toByteArray(Charsets.UTF_8)
                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key))
                String(cipher.doFinal(Base64.decode(value, Base64.DEFAULT)), Charsets.UTF_8)
            }.getOrDefault("")
        }

        private fun isCipherText(value: String): Boolean {
            val len = value.length
            if (len < 24 || len % 4 != 0) return false
            var padding = 0
            for (i in 0 until len) {
                val c = value[i]
                if (c == '=') {
                    padding++
                    if (i < len - 2) return false
                } else if (!isBase64(c)) {
                    return false
                }
            }
            val rawLen = len * 3 / 4 - padding
            return rawLen > 0 && rawLen % 16 == 0
        }

        private fun isBase64(c: Char): Boolean =
            c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '+' || c == '/'
    }

    private const val CLASS_DEF_SIZE = 32
    private const val INIT_DESC = "Lcom/github/catvod/spider/Init;"
    private const val INIT_DESC_PREFIX = "Lcom/github/catvod/spider/Init"
    private const val AES_KEY = "1234123412341234"
}
