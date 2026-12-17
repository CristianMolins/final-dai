package ar.edu.dai.robotmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.dai.robotmonitor.data.antiguedadSegundos
import ar.edu.dai.robotmonitor.data.esCritico
import ar.edu.dai.robotmonitor.data.motivoBloqueo
import ar.edu.dai.robotmonitor.local.RobotEntity

@Composable
fun RobotScreen(vm: RobotViewModel) {
    val visibles by vm.visibles.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val estado by vm.estado.collectAsStateWithLifecycle()
    val cargando by vm.cargando.collectAsStateWithLifecycle()
    val soloCriticos by vm.soloCriticos.collectAsStateWithLifecycle()
    val busqueda by vm.busqueda.collectAsStateWithLifecycle()
    val solicitudes by vm.solicitudes.collectAsStateWithLifecycle()
    val ahora by vm.ahora.collectAsStateWithLifecycle()
    val operadorCargando by vm.operadorCargando.collectAsStateWithLifecycle()
    val operadorMensaje by vm.operadorMensaje.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column {
                    Text("Robot Operations Monitor", style = MaterialTheme.typography.headlineSmall)
                    Text("DAI · Proyecto base", style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Operador", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = { vm.consultarOperador() },
                            enabled = !operadorCargando) { Text("Consultar operador") }
                        if (operadorCargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(operadorMensaje, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                OutlinedTextField(value = busqueda, onValueChange = { vm.cambiarBusqueda(it) },
                    label = { Text("Buscar por nombre o ID") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = soloCriticos, onCheckedChange = { vm.cambiarFiltro(it) })
                    Spacer(Modifier.width(10.dp))
                    Text("Solo críticos (ERROR o batería menor a 20%)")
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Button(onClick = { vm.actualizar() }, enabled = !cargando,
                        modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
                    if (cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(mensajeFlota(estado, todos.isEmpty()), style = MaterialTheme.typography.bodyMedium)
                }
            }
            item { Text("Robots: ${visibles.size}", style = MaterialTheme.typography.titleMedium) }
            if (todos.isNotEmpty() && visibles.isEmpty()) {
                item { Text("Ningún robot coincide con el filtro o la búsqueda.") }
            }
            items(visibles, key = { it.id }) { robot ->
                val solicitud = solicitudes[robot.id]
                val motivo = motivoBloqueo(robot, solicitud is EstadoSolicitud.EnCurso, ahora)
                RobotCard(robot, ahora, solicitud, motivo, onOperation = { vm.solicitar(robot.id) })
            }
        }
    }
}

private fun mensajeFlota(estado: EstadoFlota, flotaVacia: Boolean): String = when (estado) {
    EstadoFlota.CARGA_INICIAL -> "Cargando la flota por primera vez..."
    EstadoFlota.CON_DATOS -> "Datos de la última consulta exitosa."
    EstadoFlota.VACIA_CONFIRMADA -> "Flota vacía confirmada: el servidor informó cero robots."
    EstadoFlota.ERROR_SIN_DATOS -> "No se pudo consultar la flota y no hay datos guardados. Tocá Actualizar para reintentar."
    EstadoFlota.ERROR_CON_DATOS ->
        if (flotaVacia) "No se pudo actualizar. Último dato confirmado: flota sin robots."
        else "No se pudo actualizar. Se muestran los últimos datos guardados."
}

private fun textoSolicitud(solicitud: EstadoSolicitud): String = when (solicitud) {
    EstadoSolicitud.EnCurso -> "Solicitud en curso..."
    EstadoSolicitud.Aceptada -> "Solicitud aceptada por el gateway. No confirma que el robot la haya ejecutado."
    is EstadoSolicitud.Rechazada -> "Solicitud rechazada: ${solicitud.detalle}"
    EstadoSolicitud.Desconocida -> "Resultado desconocido: no hubo respuesta. No se reenvía automáticamente."
    is EstadoSolicitud.NoPermitida -> "No se envió: ${solicitud.motivo}."
}

@Composable
private fun RobotCard(
    robot: RobotEntity,
    ahora: Long,
    solicitud: EstadoSolicitud?,
    motivo: String?,
    onOperation: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("${robot.id} · ${robot.name}", style = MaterialTheme.typography.titleMedium)
            Text("Sector: ${robot.sector}")
            Text("Batería: ${robot.battery}% · Estado: ${robot.status}" + if (robot.esCritico()) " · CRÍTICO" else "")
            LinearProgressIndicator(progress = (robot.battery / 100f).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth())
            Text("Antigüedad del dato: ${robot.antiguedadSegundos(ahora)} s", style = MaterialTheme.typography.bodySmall)
            Button(onClick = onOperation, enabled = motivo == null, modifier = Modifier.fillMaxWidth()) {
                Text("Solicitar operación")
            }
            if (motivo != null && solicitud !is EstadoSolicitud.EnCurso) {
                Text("No disponible: $motivo.", style = MaterialTheme.typography.bodySmall)
            }
            if (solicitud != null) {
                Text(textoSolicitud(solicitud), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
