package com.thebrowser.ui

import android.net.http.SslCertificate
import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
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

/**
 * Reads only the certificate attached to the currently displayed browser page.
 * No URL is opened, no HEAD request is sent, and no page data leaves the device.
 * Android WebView exposes the peer leaf certificate, not the full TLS chain.
 */
fun certificateReport(url: String, sslCertificate: SslCertificate?, trusted: Boolean?): CertificateReport {
    if (!url.startsWith("https://", true)) {
        return CertificateReport(url, false, emptyList(), "This page does not use HTTPS.")
    }
    if (sslCertificate == null) {
        return CertificateReport(url, false, emptyList(), "The active browser engine did not expose a certificate for this page.")
    }
    return runCatching {
        val der = SslCertificate.saveState(sslCertificate)?.getByteArray("x509-certificate")
            ?: error("Android WebView did not expose the X.509 certificate bytes.")
        val leaf = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(der)) as X509Certificate
        val error = when (trusted) {
            false -> "WebView reported a certificate validation error for this navigation. Review the browser's security warning."
            null -> "The rendering engine supplied a certificate but did not expose its validation status."
            else -> null
        }
        CertificateReport(url, trusted == true, listOf(leaf), error)
    }.getOrElse {
        CertificateReport(url, false, emptyList(), it.message ?: "Unable to read the WebView certificate.")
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

    data class Tlv(val tag: Int, val contentStart: Int, val end: Int)
    fun readTlv(bytes: ByteArray, offset: Int, limit: Int): Tlv? {
        if (offset < 0 || offset + 2 > limit) return null
        val tag = bytes[offset].toInt() and 0xff
        val firstLength = bytes[offset + 1].toInt() and 0xff
        var contentStart = offset + 2
        val size = if (firstLength < 0x80) firstLength else {
            val count = firstLength and 0x7f
            if (count == 0 || count > 4 || contentStart + count > limit) return null
            var length = 0
            repeat(count) { length = (length shl 8) or (bytes[contentStart++].toInt() and 0xff) }
            length
        }
        val end = contentStart.toLong() + size
        if (end > limit || end < contentStart) return null
        return Tlv(tag, contentStart, end.toInt())
    }
    fun decodeOid(bytes: ByteArray, start: Int, end: Int): String {
        val subIdentifiers = mutableListOf<Long>()
        var value = 0L
        for (i in start until end) {
            val byte = bytes[i].toInt() and 0xff
            value = (value shl 7) or (byte and 0x7f).toLong()
            if (byte and 0x80 == 0) {
                subIdentifiers += value
                value = 0
            }
        }
        if (subIdentifiers.isEmpty()) return ""
        val first = subIdentifiers.removeAt(0)
        val firstArc = when {
            first < 40 -> 0
            first < 80 -> 1
            else -> 2
        }
        return (listOf(firstArc.toString(), (first - firstArc * 40).toString()) +
            subIdentifiers.map { it.toString() }).joinToString(".")
    }

    // CertificatePolicies ::= SEQUENCE OF PolicyInformation.
    // Only PolicyInformation.policyIdentifier is a policy OID; OIDs nested in
    // policyQualifiers (for example CPS/userNotice qualifiers) are deliberately excluded.
    val outerOctets = readTlv(raw, 0, raw.size)
        ?.takeIf { it.tag == 0x04 } ?: return "Unable to decode certificate policies."
    val policies = readTlv(raw, outerOctets.contentStart, outerOctets.end)
        ?.takeIf { it.tag == 0x30 } ?: return "Unable to decode certificate policies."
    val found = mutableListOf<String>()
    var position = policies.contentStart
    while (position < policies.end) {
        val info = readTlv(raw, position, policies.end) ?: break
        if (info.tag == 0x30) {
            val identifier = readTlv(raw, info.contentStart, info.end)
            if (identifier?.tag == 0x06) {
                decodeOid(raw, identifier.contentStart, identifier.end)
                    .takeIf { it.isNotBlank() }?.let(found::add)
            }
        }
        position = info.end
    }
    return found.distinct().joinToString().ifBlank { "No certificate policy identifiers supplied." }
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
