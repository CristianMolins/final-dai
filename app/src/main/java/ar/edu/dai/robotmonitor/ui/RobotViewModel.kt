package ar.edu.dai.robotmonitor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import ar.edu.dai.robotmonitor.data.RobotRepository
import ar.edu.dai.robotmonitor.mock.MockSettings
import ar.edu.dai.robotmonitor.remote.ApiClient
import ar.edu.dai.robotmonitor.remote.RobotDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RobotViewModel(app: Application, private val guardado: SavedStateHandle) : AndroidViewModel(app) {

    private val repo = RobotRepository(ApiClient(MockSettings(app)))

    private val _robots = MutableStateFlow<List<RobotDto>>(emptyList())

    private val _cargando = MutableStateFlow(false)
    val cargando = _cargando.asStateFlow()

    private val _mensaje = MutableStateFlow("Sin información")
    val mensaje = _mensaje.asStateFlow()

    val busqueda: StateFlow<String> = guardado.getStateFlow("busqueda", "")

    fun cambiarBusqueda(texto: String) { guardado["busqueda"] = texto }

    val visibles: StateFlow<List<RobotDto>> =
        combine(_robots, busqueda) { lista, texto ->
            lista.filter { robot ->
                robot.name.contains(texto, ignoreCase = true) || robot.id.contains(texto, ignoreCase = true)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun actualizar() {
        if (_cargando.value) return
        _cargando.value = true
        viewModelScope.launch {
            try {
                _robots.value = repo.obtenerRobots()
                _mensaje.value = "Consulta finalizada"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _mensaje.value = "No se pudo consultar la flota"
            } finally {
                _cargando.value = false
            }
        }
    }

    private val _resultado = MutableStateFlow("Sin solicitudes")
    val resultado = _resultado.asStateFlow()

    fun solicitar(id: String) {
        viewModelScope.launch {
            _resultado.value = "Enviando solicitud..."
            try {
                val reply = repo.solicitarOperacion(id)
                _resultado.value = if (reply.accepted) "Solicitud aceptada" else "Solicitud rechazada"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _resultado.value = "Resultado desconocido"
            }
        }
    }

    private val _operadorCargando = MutableStateFlow(false)
    val operadorCargando = _operadorCargando.asStateFlow()

    private val _operadorMensaje = MutableStateFlow("Sin consulta")
    val operadorMensaje = _operadorMensaje.asStateFlow()

    fun consultarOperador() {
        if (_operadorCargando.value) return
        _operadorCargando.value = true
        viewModelScope.launch {
            _operadorMensaje.value = "Consultando operador..."
            try {
                _operadorMensaje.value = repo.consultarOperador()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _operadorMensaje.value = "No se pudo consultar el operador."
            } finally {
                _operadorCargando.value = false
            }
        }
    }

    init {
        actualizar()
    }
}
