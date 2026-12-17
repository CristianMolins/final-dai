package ar.edu.dai.robotmonitor.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import ar.edu.dai.robotmonitor.data.ResultadoSolicitud
import ar.edu.dai.robotmonitor.data.RobotRepository
import ar.edu.dai.robotmonitor.data.esCritico
import ar.edu.dai.robotmonitor.data.motivoBloqueo
import ar.edu.dai.robotmonitor.local.RobotDatabase
import ar.edu.dai.robotmonitor.local.RobotEntity
import ar.edu.dai.robotmonitor.mock.MockSettings
import ar.edu.dai.robotmonitor.remote.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EstadoFlota { CARGA_INICIAL, CON_DATOS, VACIA_CONFIRMADA, ERROR_SIN_DATOS, ERROR_CON_DATOS }

sealed interface EstadoSolicitud {
    data object EnCurso : EstadoSolicitud
    data object Aceptada : EstadoSolicitud
    data class Rechazada(val detalle: String) : EstadoSolicitud
    data object Desconocida : EstadoSolicitud
    data class NoPermitida(val motivo: String) : EstadoSolicitud
}

class RobotViewModel(app: Application, private val guardado: SavedStateHandle) : AndroidViewModel(app) {

    private val repo = RobotRepository(
        ApiClient(MockSettings(app)),
        RobotDatabase.get(app).robotDao(),
        app.getSharedPreferences("flota", Context.MODE_PRIVATE)
    )

    private val filas: StateFlow<List<RobotEntity>?> =
        repo.robots.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val todos: StateFlow<List<RobotEntity>> =
        filas.map { it ?: emptyList() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _cargando = MutableStateFlow(false)
    val cargando = _cargando.asStateFlow()

    private val _huboError = MutableStateFlow(false)

    val estado: StateFlow<EstadoFlota> =
        combine(filas, repo.huboSync, _cargando, _huboError) { lista, huboSync, _, error ->
            if (lista == null) return@combine EstadoFlota.CARGA_INICIAL
            val hayDatos = lista.isNotEmpty() || huboSync
            when {
                !hayDatos && error -> EstadoFlota.ERROR_SIN_DATOS
                !hayDatos -> EstadoFlota.CARGA_INICIAL
                error -> EstadoFlota.ERROR_CON_DATOS
                lista.isEmpty() -> EstadoFlota.VACIA_CONFIRMADA
                else -> EstadoFlota.CON_DATOS
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, EstadoFlota.CARGA_INICIAL)

    fun actualizar() {
        if (_cargando.value) return
        _cargando.value = true
        viewModelScope.launch {
            try {
                repo.actualizar()
                _huboError.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _huboError.value = true
            } finally {
                _cargando.value = false
            }
        }
    }

    val soloCriticos: StateFlow<Boolean> = guardado.getStateFlow("solo_criticos", false)
    val busqueda: StateFlow<String> = guardado.getStateFlow("busqueda", "")

    fun cambiarFiltro(activo: Boolean) { guardado["solo_criticos"] = activo }
    fun cambiarBusqueda(texto: String) { guardado["busqueda"] = texto }

    val visibles: StateFlow<List<RobotEntity>> =
        combine(filas, soloCriticos, busqueda) { lista, criticos, texto ->
            (lista ?: emptyList()).filter { robot ->
                (!criticos || robot.esCritico()) &&
                    (robot.name.contains(texto, ignoreCase = true) || robot.id.contains(texto, ignoreCase = true))
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _ahora = MutableStateFlow(System.currentTimeMillis())
    val ahora = _ahora.asStateFlow()

    private val _solicitudes = MutableStateFlow<Map<String, EstadoSolicitud>>(emptyMap())
    val solicitudes = _solicitudes.asStateFlow()

    fun solicitar(id: String) {
        val robot = filas.value?.firstOrNull { it.id == id } ?: return
        val hayEnCurso = _solicitudes.value[id] is EstadoSolicitud.EnCurso

        val motivo = motivoBloqueo(robot, hayEnCurso, System.currentTimeMillis())
        if (motivo != null) {
            if (!hayEnCurso) _solicitudes.update { it + (id to EstadoSolicitud.NoPermitida(motivo)) }
            return
        }

        _solicitudes.update { it + (id to EstadoSolicitud.EnCurso) }
        viewModelScope.launch {
            val nuevo: EstadoSolicitud = when (val resultado = repo.solicitarOperacion(id)) {
                ResultadoSolicitud.Aceptada -> EstadoSolicitud.Aceptada
                is ResultadoSolicitud.Rechazada -> EstadoSolicitud.Rechazada(resultado.detalle)
                ResultadoSolicitud.Desconocida -> EstadoSolicitud.Desconocida
            }
            _solicitudes.update { it + (id to nuevo) }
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
        viewModelScope.launch {
            while (true) {
                delay(1000)
                _ahora.value = System.currentTimeMillis()
            }
        }
    }
}
