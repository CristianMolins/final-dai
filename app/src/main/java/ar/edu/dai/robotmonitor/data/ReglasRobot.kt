package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.local.RobotEntity

const val BATERIA_MINIMA = 20

fun RobotEntity.esCritico(): Boolean = status == "ERROR" || battery < BATERIA_MINIMA
