package fabrika

import java.io.Closeable
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.DatagramChannel
import kotlin.math.abs

/** LAN protocol shared with the original build. Host simulates both tanks. */
class CityNetwork(
    private val samples: List<Plan>,
    private val choice: Int,
    address: String? = null,
    port: Int = PORT
) : Closeable {
    companion object {
        const val PORT = 39761
        const val MAGIC = 0x46414243 // Terrain event acknowledgements and ground targeting.

        fun addresses(): String = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>().filterNot { it.isLoopbackAddress }
                .take(2).joinToString(" / ") { it.hostAddress ?: "" }
        }.getOrDefault("")

        fun ipv4(address: String): InetAddress {
            val parts = address.split('.')
            require(parts.size == 4)
            val bytes = ByteArray(4) { i ->
                val value = parts[i].toIntOrNull() ?: throw IllegalArgumentException("IP")
                require(value in 0..255 && value.toString() == parts[i])
                value.toByte()
            }
            require(parts[0].toInt() in 1..223)
            return InetAddress.getByAddress(bytes)
        }
    }

    private val host = address == null
    private var peer = address?.let { InetSocketAddress(ipv4(it),port) }
    val match = CityMatch(samples[if (host) choice else 0],samples[if (host) 0 else choice],false,if (host) 0 else 1)
    private val channel = DatagramChannel.open().also {
        try {
            it.configureBlocking(false)
            it.socket().bind(InetSocketAddress(if (host) port else 0))
        } catch (e: Exception) {
            it.close()
            throw e
        }
    }
    val localPort get() = channel.socket().localPort
    private var sequence = 0
    private var lastPacket = 0
    private var silence = 0f
    private var sendIn = 0f
    private var acknowledged=0
    private val buffer = ByteBuffer.allocate(1017).order(ByteOrder.LITTLE_ENDIAN)
    var connected = false
        private set
    var message = if (host) "ЖДУ ИГРОКА" else "ПОДКЛЮЧЕНИЕ"
        private set

    private fun encode() {
        buffer.clear()
        with(buffer) {
            putInt(MAGIC)
            putInt(++sequence)
            putInt(match.local)
            putInt(choice)
            if (!host) {
                val cmd = match.commands[1]
                putFloat(cmd.gas)
                putFloat(cmd.steer)
                putFloat(cmd.aim)
                putInt(cmd.ammo)
                putInt(match.streets.revision)
                put(((cmd.ground shl 2) or (if (cmd.fire) 1 else 0) or (if (cmd.launch) 2 else 0)).toByte())
            } else {
                putFloat(match.elapsed)
                for (d in match.drivers) {
                    putFloat(d.x)
                    putFloat(d.y)
                    putFloat(d.hull)
                    putFloat(d.aim)
                    putFloat(d.aux)
                    putFloat(d.speed)
                    putFloat(d.reload)
                    putFloat(d.salvo)
                    putFloat(d.small)
                    putFloat(d.flash)
                    putFloat(d.hurt)
                    putInt(d.life)
                    d.wreck.writeAngles(this)
                    d.wreck.write(this)
                    putInt(d.wreck.tracks)
                    putInt(d.lastDamage)
                    putFloat(d.notice)
                    putFloat(d.missileTime)
                    putFloat(d.missileX)
                    putFloat(d.missileY)
                    putFloat(d.course)
                }
                putInt(acknowledged)
                for(i in acknowledged until minOf(acknowledged+128,match.streets.revision))
                    putInt(match.streets.event(i))
            }
            flip()
        }
    }

    private fun decode(): Boolean = with(buffer) {
        if(host && remaining()!=37) return false
        if(!host && (remaining() !in 504..1016 || remaining()%4!=0)) return false
        if(int!=MAGIC) return false
        val seq = int
        val side = int
        val index = int
        if (seq <= lastPacket || side != 1-match.local || index !in samples.indices) return false
        for (i in 16..(if(host) 28 else 496) step 4) {
            val v = getFloat(i)
            if (!v.isFinite() || abs(v) > 100000) return false
        }
        if (lastPacket == 0) match.drivers[side] = CityDriver(samples[index],side)
        if (host) {
            val ack=getInt(32)
            if(ack !in 0..match.streets.revision) return false
            acknowledged=ack
            val flags = get(36).toInt()
            match.commands[1] = CityCommand(float.coerceIn(-1f,1f),float.coerceIn(-1f,1f),
                wrapAngle(float),int.coerceIn(0,7),fire = flags and 1 != 0,launch = flags and 2 != 0,ground=(flags ushr 2).coerceIn(0,2))
        } else {
            match.elapsed = float
            for (d in match.drivers) {
                d.p = CityPoint(float.coerceIn(1f,51f),float.coerceIn(1f,51f))
                d.hull = wrapAngle(float)
                d.aim = wrapAngle(float)
                d.aux = wrapAngle(float)
                d.speed = float
                d.reload = float
                d.salvo = float.coerceIn(0f,6f)
                d.small = float
                d.flash = float
                d.hurt = float
                d.life = int.coerceIn(0,d.maxLife)
                d.wreck.readAngles(this)
                d.wreck.read(this)
                d.wreck.tracks = int and 3
                d.lastDamage = int.coerceIn(0,d.maxLife)
                d.notice = float.coerceIn(0f,1.15f)
                d.missileTime = float
                d.missile = CityPoint(float,float)
                d.course = float
            }
            val start=int
            if(start in 0..match.streets.revision) {
                var index=start
                while(hasRemaining()) {
                    val code=int
                    if(index++==match.streets.revision && code ushr 20 in 0..7) match.streets.replay(code)
                }
            }
        }
        lastPacket = seq
        connected = true
        silence = 0f
        true
    }

    fun tick(dt: Float) {
        try {
            silence += dt
            sendIn -= dt
            for (i in 0 until 12) {
                buffer.clear()
                val sender = channel.receive(buffer) as? InetSocketAddress ?: break
                buffer.flip()
                if ((peer == null || peer == sender) && decode()) peer = sender
            }
            if ((silence > 4 && lastPacket > 0) || (silence > 12 && !host)) lost()
            if (host && connected) {
                if (silence > .4f) match.commands[1] = CityCommand(aim = match.drivers[1].aim)
                match.simulate(dt)
            }
            val remote = peer
            if (remote != null && sendIn <= 0) {
                sendIn = .033f
                encode()
                channel.send(buffer,remote)
            }
        } catch (_: IOException) {
            lost()
        }
    }

    private fun lost() {
        connected = false
        message = "НЕТ СВЯЗИ"
    }

    override fun close() = channel.close()
}
