package models

// BD-11: resultado de la prueba de concepto en MongoDB

// Una operación: lo que se ejecutó (en sintaxis de mongosh) y lo que devolvió
final case class OperacionNoSql(numero: Int, tipo: String, sentencia: String, resultado: List[String])

// El documento de ejemplo (en JSON) y las operaciones en orden
final case class ResultadoNoSql(ejemplo: String, operaciones: List[OperacionNoSql])
