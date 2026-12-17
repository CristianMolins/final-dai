package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.mock.OperatorSource
import ar.edu.dai.robotmonitor.remote.ApiClient
import ar.edu.dai.robotmonitor.remote.OperationReply
import ar.edu.dai.robotmonitor.remote.RobotDto

class RobotRepository(private val client: ApiClient) {

    suspend fun obtenerRobots(): List<RobotDto> = client.api.obtenerRobots()

    suspend fun solicitarOperacion(id: String): OperationReply = client.api.solicitarOperacion(id)

    suspend fun consultarOperador(): String {
        val publico = client.operatorSource() == OperatorSource.PUBLIC
        val origen = if (publico) "HTTPS público" else "Mock local"
        val api = if (publico) client.publicOperator else client.mockOperator
        val ficha = api.consultarOperador()
        return "$origen: ${ficha.name} (${ficha.username})"
    }
}
