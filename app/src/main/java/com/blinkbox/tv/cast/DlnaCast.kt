package com.blinkbox.tv.cast

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 基础 DLNA / UPnP 投屏：
 * SSDP 搜索局域网 MediaRenderer，解析设备描述拿到 AVTransport 控制地址，
 * 再通过 SOAP 把视频地址推给电视播放。
 */
data class DlnaDevice(val name: String, val controlUrl: String)

object DlnaCast {

    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun discover(context: Context, timeoutMs: Long = 4000): List<DlnaDevice> =
        withContext(Dispatchers.IO) {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = runCatching {
                wifi?.createMulticastLock("blinkbox-dlna")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()
            try {
                val locations = mutableSetOf<String>()
                runCatching {
                    DatagramSocket().use { socket ->
                        socket.soTimeout = 1200
                        socket.broadcast = true
                        val message = buildString {
                            append("M-SEARCH * HTTP/1.1\r\n")
                            append("HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n")
                            append("MAN: \"ssdp:discover\"\r\n")
                            append("MX: 3\r\n")
                            append("ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n")
                        }
                        val payload = message.toByteArray()
                        val target = InetAddress.getByName(SSDP_ADDRESS)
                        repeat(2) {
                            runCatching { socket.send(DatagramPacket(payload, payload.size, target, SSDP_PORT)) }
                        }
                        val deadline = System.currentTimeMillis() + timeoutMs
                        val buffer = ByteArray(8192)
                        while (System.currentTimeMillis() < deadline) {
                            val packet = DatagramPacket(buffer, buffer.size)
                            val received = runCatching { socket.receive(packet); true }.getOrDefault(false)
                            if (!received) continue
                            val text = String(packet.data, 0, packet.length)
                            text.lineSequence()
                                .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                                ?.substringAfter(":")
                                ?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?.let { locations.add(it) }
                        }
                    }
                }
                locations.mapNotNull { resolve(it) }.distinctBy { it.controlUrl }
            } finally {
                runCatching { lock?.release() }
            }
        }

    private fun resolve(location: String): DlnaDevice? = runCatching {
        val xml = client.newCall(Request.Builder().url(location).build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
        } ?: return null
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val name = doc.getElementsByTagName("friendlyName").item(0)?.textContent?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null
        val services = doc.getElementsByTagName("service")
        var control: String? = null
        for (index in 0 until services.length) {
            val node = services.item(index) as? Element ?: continue
            val type = node.getElementsByTagName("serviceType").item(0)?.textContent.orEmpty()
            if (type.contains("AVTransport")) {
                control = node.getElementsByTagName("controlURL").item(0)?.textContent?.trim()
                if (!control.isNullOrBlank()) break
            }
        }
        val controlUrl = control?.takeIf { it.isNotBlank() } ?: return null
        DlnaDevice(name, URL(URL(location), controlUrl).toString())
    }.getOrNull()

    suspend fun play(device: DlnaDevice, url: String, title: String): String =
        withContext(Dispatchers.IO) {
            runCatching {
                soap(
                    device.controlUrl,
                    "SetAVTransportURI",
                    "<InstanceID>0</InstanceID>" +
                        "<CurrentURI>${escapeXml(url)}</CurrentURI>" +
                        "<CurrentURIMetaData>${escapeXml(metadata(title, url))}</CurrentURIMetaData>",
                )
                soap(
                    device.controlUrl,
                    "Play",
                    "<InstanceID>0</InstanceID><Speed>1</Speed>",
                )
                "已投屏到 ${device.name}"
            }.getOrElse { "投屏失败：${it.message ?: "设备无响应"}" }
        }

    private fun metadata(title: String, url: String): String =
        "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" " +
            "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
            "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">" +
            "<item id=\"1\" parentID=\"0\" restricted=\"1\">" +
            "<dc:title>${escapeXml(title)}</dc:title>" +
            "<upnp:class>object.item.videoItem</upnp:class>" +
            "<res protocolInfo=\"http-get:*:video/*:*\">${escapeXml(url)}</res>" +
            "</item></DIDL-Lite>"

    private fun soap(url: String, action: String, body: String) {
        val envelope = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
            "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body>" +
            "<u:$action xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">$body</u:$action>" +
            "</s:Body></s:Envelope>"
        val request = Request.Builder()
            .url(url)
            .header("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#$action\"")
            .post(envelope.toRequestBody("text/xml; charset=utf-8".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
        }
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
