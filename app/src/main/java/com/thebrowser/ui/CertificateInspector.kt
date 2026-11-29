package com.thebrowser.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.interfaces.ECPublicKey
import javax.net.ssl.HttpsURLConnection

data class CertificateReport(
    val url: String,
    val secure: Boolean,
    val chain: List<X509Certificate>,
    val error: String? = null,
) {
    val leaf: X509Certificate? get() = chain.firstOrNull()
}

suspend fun inspectCertificate(url: String): CertificateReport = withContext(Dispatchers.IO) {
    if (!url.startsWith("https://", true)) return@withContext CertificateReport(url, false, emptyList(), "This page does not use HTTPS.")
    var connection: HttpsURLConnection? = null
    try {
        connection = (URL(url).openConnection() as HttpsURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 10000
            instanceFollowRedirects = true
            requestMethod = "HEAD"
            setRequestProperty("User-Agent", "Hydrogen certificate inspector")
        }
        connection.connect()
        val chain = connection.serverCertificates.filterIsInstance<X509Certificate>()
        CertificateReport(connection.url.toString(), chain.isNotEmpty(), chain)
    } catch (e: Exception) {
        CertificateReport(url, false, emptyList(), e.message ?: e.javaClass.simpleName)
    } finally {
        runCatching { connection?.disconnect() }
    }
}

private fun X509Certificate.field(key: String): String {
    val dn = subjectX500Principal.name
    return Regex("(?i)(?:^|,)\\s*" + Regex.escape(key) + "=([^,]+)").find(dn)?.groupValues?.getOrNull(1)?.trim()?.trim('"').orEmpty()
}
private fun X509Certificate.issuerField(key: String): String {
    val dn = issuerX500Principal.name
    return Regex("(?i)(?:^|,)\\s*" + Regex.escape(key) + "=([^,]+)").find(dn)?.groupValues?.getOrNull(1)?.trim()?.trim('"').orEmpty()
}
private fun X509Certificate.hex(bytes: ByteArray?): String = bytes?.joinToString("") { "%02X".format(it) }.orEmpty().ifBlank { "Not supplied" }
private fun X509Certificate.fingerprint(algorithm: String): String =
    runCatching { MessageDigest.getInstance(algorithm).digest(encoded).joinToString(":") { "%02X".format(it) } }.getOrDefault("Unavailable")
private fun X509Certificate.extensionHex(oid: String): String = hex(getExtensionValue(oid))
private fun X509Certificate.extensionOids(oid: String): String {
    val raw = getExtensionValue(oid) ?: return "Not supplied"
    val found = mutableListOf<String>()
    fun length(bytes: ByteArray, offset: Int): Pair<Int, Int> {
        val first = bytes[offset].toInt() and 0xff
        if (first < 128) return first to offset + 1
        val count = first and 0x7f
        var size = 0
        for (i in 0 until count) size = (size shl 8) or (bytes[offset + 1 + i].toInt() and 0xff)
        return size to offset + 1 + count
    }
    fun oidText(bytes: ByteArray, start: Int, end: Int): String {
        if (start >= end) return ""
        val first = bytes[start].toInt() and 0xff
        val firstArc = minOf(first / 40, 2)
        val arcs = mutableListOf(firstArc.toString(), (first - firstArc * 40).toString())
        var value = 0L
        for (i in start + 1 until end) {
            val b = bytes[i].toInt() and 0xff
            value = (value shl 7) or (b and 0x7f).toLong()
            if (b and 0x80 == 0) { arcs.add(value.toString()); value = 0 }
        }
        return arcs.joinToString(".")
    }
    fun walk(bytes: ByteArray, start: Int, end: Int) {
        var i = start
        while (i < end) {
            val tag = bytes[i].toInt() and 0xff
            val (size, contentStart) = length(bytes, i + 1)
            val contentEnd = (contentStart + size).coerceAtMost(end)
            if (tag == 0x06) found.add(oidText(bytes, contentStart, contentEnd))
            else if (tag and 0x20 != 0) walk(bytes, contentStart, contentEnd)
            i = contentEnd
        }
    }
    runCatching {
        val (size, start) = length(raw, 1)
        walk(raw, start, (start + size).coerceAtMost(raw.size))
    }
    return found.distinct().joinToString().ifBlank { "No policy OIDs decoded; encoded extension: " + hex(raw) }
}

private fun X509Certificate.extensionUrls(oid: String): String {
    val raw = getExtensionValue(oid) ?: return "Not supplied"
    val text = raw.map { (it.toInt() and 0xff).toChar() }.joinToString("")
    val urls = Regex("https?://[^\\u0000-\\u0020\\u007f<>\\\"']+").findAll(text).map { it.value.trimEnd('.', ')', ',', ';') }.distinct().toList()
    return urls.joinToString("\\n").ifBlank { "Extension present; encoded value: " + hex(raw) }
}
private fun X509Certificate.keySize(): String = when (val key = publicKey) {
    is RSAPublicKey -> "${key.modulus.bitLength()} bits"
    is ECPublicKey -> "${key.params.order.bitLength()} bits"
    else -> "Not exposed for ${key.algorithm}"
}
private fun X509Certificate.keyUsageText(): String {
    val names = listOf("Digital signature", "Content commitment", "Key encipherment", "Data encipherment", "Key agreement", "Certificate signing", "CRL signing", "Encipher only", "Decipher only")
    return keyUsage?.toList()?.mapIndexedNotNull { i, enabled -> if (enabled) names.getOrNull(i) else null }?.joinToString().orEmpty().ifBlank { "Not specified" }
}
private fun X509Certificate.extendedUsageText(): String = runCatching { extendedKeyUsage?.joinToString().orEmpty().ifBlank { "Not specified" } }.getOrDefault("Not available")

fun CertificateReport.value(section: String, field: String): String {
    val cert = leaf ?: return error ?: "Unavailable: no verified certificate was returned."
    val chainNames = chain.mapIndexed { i, c -> "${if (i == 0) "Leaf/server" else if (i == chain.lastIndex && c.subjectX500Principal == c.issuerX500Principal) "Root CA" else "Intermediate CA ${i}"}: ${c.subjectX500Principal.name}" } + if (chain.lastOrNull()?.let { it.subjectX500Principal == it.issuerX500Principal } == true) emptyList() else listOf("Root CA: not sent by the server; trust anchor is supplied by the Android system store.")
    return when (section) {
        "subject" -> when(field) {
            "CN" -> cert.field("CN"); "O" -> cert.field("O"); "OU" -> cert.field("OU"); "C" -> cert.field("C"); "ST" -> cert.field("ST"); "L" -> cert.field("L"); else -> cert.subjectX500Principal.name
        }
        "issuer" -> when(field) {
            "CN" -> cert.issuerField("CN"); "O" -> cert.issuerField("O"); "OU" -> cert.issuerField("OU"); "C" -> cert.issuerField("C"); "ST" -> cert.issuerField("ST"); "L" -> cert.issuerField("L"); else -> cert.issuerX500Principal.name
        }
        "san" -> runCatching { cert.subjectAlternativeNames?.filter { it.size > 1 && it[0] == 2 }?.mapNotNull { it[1]?.toString() }?.distinct()?.joinToString().orEmpty().ifBlank { "No DNS SAN entries" } }.getOrDefault("Not available")
        "validity" -> "Valid from ${cert.notBefore} until ${cert.notAfter}"
        "expired" -> when { System.currentTimeMillis() < cert.notBefore.time -> "Not yet valid"; System.currentTimeMillis() > cert.notAfter.time -> "Expired"; else -> "Currently within validity dates" }
        "period" -> "${((cert.notAfter.time - cert.notBefore.time).coerceAtLeast(0) / 86400000L)} days"
        "publicKey" -> cert.publicKey.algorithm + " · " + cert.keySize() + "\\n" + cert.publicKey.format + "\\n" + java.util.Base64.getEncoder().encodeToString(cert.publicKey.encoded)
        "signatureAlgorithm" -> cert.sigAlgName + " (" + cert.sigAlgOID + ")"
        "signature" -> cert.hex(cert.signature)
        "keyUsage" -> cert.keyUsageText()
        "extendedUsage" -> cert.extendedUsageText()
        "basicConstraints" -> if (cert.basicConstraints >= 0) "CA certificate; path length ${cert.basicConstraints}" else "End-entity certificate (CA: false)"
        "serial" -> cert.serialNumber.toString(16).uppercase()
        "ski" -> cert.extensionHex("2.5.29.14")
        "aki" -> cert.extensionHex("2.5.29.35")
        "sha256" -> cert.fingerprint("SHA-256")
        "sha1" -> cert.fingerprint("SHA-1")
        "policies" -> cert.extensionOids("2.5.29.32")
        "crl" -> cert.extensionUrls("2.5.29.31")
        "aia" -> cert.extensionUrls("1.3.6.1.5.5.7.1.1")
        "ocsp" -> cert.extensionUrls("1.3.6.1.5.5.7.1.1").lineSequence().filter { it.contains("ocsp", true) }.joinToString().ifBlank { "No OCSP URL identified in AIA" }
        "caIssuers" -> cert.extensionUrls("1.3.6.1.5.5.7.1.1").lineSequence().filter { it.contains("ca", true) || it.contains("issuer", true) }.joinToString().ifBlank { "No CA issuer URL identified in AIA" }
        "ct" -> if (cert.getExtensionValue("1.3.6.1.4.1.11129.2.4.2") != null) "Embedded SCT extension is present. SCTs delivered through TLS or OCSP may not be exposed by this certificate API." else "No embedded SCT extension. SCTs may still be delivered separately through TLS or OCSP."
        "scts" -> cert.extensionHex("1.3.6.1.4.1.11129.2.4.2")
        "chain" -> chainNames.joinToString("\\n")
        "trust" -> if (secure) "TLS handshake completed using Android's default certificate and hostname validation." else error ?: "Certificate trust could not be verified."
        else -> "Not available"
    }
}
