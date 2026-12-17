package ar.edu.dai.robotmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.dai.robotmonitor.remote.RobotDto

@Composable
fun RobotScreen(vm: RobotViewModel) {
    val visibles by vm.visibles.collectAsStateWithLifecycle()
    val cargando by vm.cargando.collectAsStateWithLifecycle()
    val mensaje by vm.mensaje.collectAsStateWithLifecycle()
    val resultado by vm.resultado.collectAsStateWithLifecycle()
    val busqueda by vm.busqueda.collectAsStateWithLifecycle()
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
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Button(onClick = { vm.actualizar() }, enabled = !cargando,
                        modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
                    if (cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(mensaje, style = MaterialTheme.typography.bodyMedium)
                    Text("Resultado: $resultado", style = MaterialTheme.typography.bodyMedium)
                }
            }
            item { Text("Robots: ${visibles.size}", style = MaterialTheme.typography.titleMedium) }
            items(visibles, key = { it.id }) { robot ->
                RobotCard(robot, onOperation = { vm.solicitar(robot.id) })
            }
        }
    }
}

@Composable
private fun RobotCard(robot: RobotDto, onOperation: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("${robot.id} · ${robot.name}", style = MaterialTheme.typography.titleMedium)
            Text("Sector: ${robot.sector}")
            Text("Batería: ${robot.battery}% · Estado: ${robot.status}")
            LinearProgressIndicator(progress = (robot.battery / 100f).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth())
            val seconds = ((System.currentTimeMillis() - robot.updatedAt) / 1000L).coerceAtLeast(0)
            Text("Antigüedad al renderizar: ${seconds}s", style = MaterialTheme.typography.bodySmall)
            Button(onClick = onOperation, modifier = Modifier.fillMaxWidth()) {
                Text("Solicitar operación")
            }
        }
    }
}
