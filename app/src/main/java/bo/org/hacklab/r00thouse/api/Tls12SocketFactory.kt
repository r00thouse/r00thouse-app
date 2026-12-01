package bo.org.hacklab.r00thouse.api

import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Android 4.4 supports TLS 1.2 but does not enable it by default. OkHttp's
 * ConnectionSpec can only narrow the protocols a socket already allows, so add
 * TLS 1.2 to the enabled set before the handshake. Certificates are still
 * validated by the platform trust manager.
 */
class Tls12SocketFactory : SSLSocketFactory() {

    private val delegate: SSLSocketFactory = try {
        SSLContext.getInstance("TLSv1.2").apply { init(null, null, null) }.socketFactory
    } catch (e: Exception) {
        SSLContext.getInstance("TLS").apply { init(null, null, null) }.socketFactory
    }

    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(host: String?, port: Int): Socket =
        enable(delegate.createSocket(host, port))

    override fun createSocket(
        host: String?,
        port: Int,
        localHost: InetAddress?,
        localPort: Int
    ): Socket = enable(delegate.createSocket(host, port, localHost, localPort))

    override fun createSocket(
        host: InetAddress?,
        port: Int
    ): Socket = enable(delegate.createSocket(host, port))

    override fun createSocket(
        address: InetAddress?,
        port: Int,
        localAddress: InetAddress?,
        localPort: Int
    ): Socket = enable(delegate.createSocket(address, port, localAddress, localPort))

    override fun createSocket(socket: Socket?, host: String?, port: Int, autoClose: Boolean): Socket =
        enable(delegate.createSocket(socket, host, port, autoClose))

    private fun enable(socket: Socket): Socket {
        if (socket is SSLSocket && socket.supportedProtocols.contains(TLS_1_2)) {
            val protocols = LinkedHashSet(socket.enabledProtocols.asList())
            protocols.add(TLS_1_2)
            socket.enabledProtocols = protocols.toTypedArray()
        }
        return socket
    }

    companion object {
        private const val TLS_1_2 = "TLSv1.2"

        fun systemTrustManager(): X509TrustManager {
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(null as KeyStore?)
            return factory.trustManagers.filterIsInstance<X509TrustManager>().first()
        }
    }
}
