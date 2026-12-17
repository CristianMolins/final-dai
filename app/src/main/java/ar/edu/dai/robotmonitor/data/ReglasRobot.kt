package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.local.RobotEntity

const val BATERIA_MINIMA = 20
const val ANTIGUEDAD_MAXIMA_SEG = 30L

fun RobotEntity.esCritico(): Boolean = status == "ERROR" || battery < BATERIA_MINIMA

fun RobotEntity.antiguedadSegundos(ahora: Long): Long = ((ahora - updatedAt) / 1000L).coerceAtLeast(0)

fun motivoBloqueo(robot: RobotEntity, hayEnCurso: Boolean, ahora: Long): String? = when {
    hayEnCurso -> "ya hay una solicitud en curso para este robot"
    robot.status != "IDLE" -> "el robot no está libre (estado ${robot.status})"
    robot.battery < BATERIA_MINIMA -> "batería insuficiente (${robot.battery}%)"
    robot.antiguedadSegundos(ahora) > ANTIGUEDAD_MAXIMA_SEG ->
        "telemetría desactualizada (${robot.antiguedadSegundos(ahora)} s)"
    else -> null
}
