package com.clientify.data.api

import okhttp3.Dns
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object SmartDns : Dns {

    private val dnsExecutor = Executors.newFixedThreadPool(4) { r ->
        Thread(r, "clientify-dns").apply { isDaemon = true }
    }

    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname == "127.0.0.1" || hostname == "localhost") {
            return listOf(InetAddress.getByAddress(hostname, byteArrayOf(127, 0, 0, 1)))
        }

        val systemAddrs = resolveSystemWithTimeout(hostname, 2500L)
        val ipv4 = systemAddrs.filterIsInstance<Inet4Address>()
        if (ipv4.isNotEmpty()) {
            return ipv4
        }

        val dohIps = resolveViaDoh(hostname)
        if (dohIps.isNotEmpty()) {
            return dohIps
        }

        if (systemAddrs.isNotEmpty()) {
            return systemAddrs
        }

        throw UnknownHostException("Не удалось определить IP для $hostname")
    }

    private fun resolveSystemWithTimeout(hostname: String, timeoutMs: Long): List<InetAddress> {
        val future = dnsExecutor.submit(Callable {
            InetAddress.getAllByName(hostname).toList()
        })
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            future.cancel(true)
            emptyList()
        }
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val encoded = URLEncoder.encode(hostname, "UTF-8")
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$encoded&type=A",
            "https://8.8.8.8/resolve?name=$encoded&type=A"
        )
        for (urlStr in endpoints) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/dns-json")
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val answers = JSONObject(body).optJSONArray("Answer") ?: continue
                    val out = mutableListOf<InetAddress>()
                    for (i in 0 until answers.length()) {
                        val ans = answers.optJSONObject(i) ?: continue
                        if (ans.optInt("type") == 1) {
                            val ip = ans.optString("data").trim()
                            if (ip.isNotBlank()) {
                                runCatching { InetAddress.getByName(ip) }.getOrNull()?.let {
                                    if (it is Inet4Address) out.add(it)
                                }
                            }
                        }
                    }
                    if (out.isNotEmpty()) return out
                }
            } catch (_: Exception) {
                // try next DoH provider
            } finally {
                conn?.disconnect()
            }
        }
        return emptyList()
    }
}
