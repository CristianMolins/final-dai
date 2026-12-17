package ar.edu.dai.robotmonitor.data

import android.content.SharedPreferences
import ar.edu.dai.robotmonitor.local.RobotDao
import ar.edu.dai.robotmonitor.local.RobotEntity
import ar.edu.dai.robotmonitor.mock.OperatorSource
import ar.edu.dai.robotmonitor.remote.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ResultadoSolicitud {
    data object Aceptada : ResultadoSolicitud
    data class Rechazada(val detalle: String) : ResultadoSolicitud
    data object Desconocida : ResultadoSolicitud
}

class RobotRepository(
    private val client: ApiClient,
    private val dao: RobotDao,
    private val prefs: SharedPreferences
) {

    val robots: Flow<List<RobotEntity>> = dao.observarTodos()

    private val _huboSync = MutableStateFlow(prefs.getBoolean("hubo_sync", false))
    val huboSync = _huboSync.asStateFlow()

    suspend fun actualizar() {
        val remotos = client.api.obtenerRobots()
        val entidades = remotos.map { RobotEntity(id= it.id, name = it.name, battery = it.battery, sector = it.sector, status = it.status, updatedAt= it.updatedAt) }
        dao.actualizarLista(entidades)
        prefs.edit().putBoolean("hubo_sync", true).apply()
        _huboSync.value = true
    }

    suspend fun solicitarOperacion(id: String): ResultadoSolicitud = try {
        val reply = client.api.solicitarOperacion(id)
        if (reply.accepted) ResultadoSolicitud.Aceptada else ResultadoSolicitud.Rechazada(reply.detail)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ResultadoSolicitud.Desconocida
    }

    suspend fun consultarOperador(): String {
        val publico = client.operatorSource() == OperatorSource.PUBLIC
        val origen = if (publico) "HTTPS público" else "Mock local"
        val api = if (publico) client.publicOperator else client.mockOperator
        val ficha = api.consultarOperador()
        return "$origen: ${ficha.name} (${ficha.username})"
    }
}
