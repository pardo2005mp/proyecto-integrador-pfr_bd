package views

import models.{
  Descarte,
  DetalleRegistro,
  Destino,
  FilaRota,
  Motivo,
  PeliculaLimpia,
  ResultadoLimpieza,
  ResultadoRegla,
  ResumenEjecucion,
  ResumenExportacion,
  ResumenValidacion,
  TablaCargada
}

// Única parte del programa principal que imprime en consola (las pruebas imprimen su propio reporte)
object ConsolaView:

  private val separador = "-" * 86
  private val separadorAncho = "-" * 112
  // Máximo de filas rotas o descartes que se listan uno por uno (el resto se avisa)
  private val maximoDetalle = 20

  // ---------- Avance 2: limpieza del dataset completo ----------

  def mostrarLimpieza(resultado: ResultadoLimpieza): Unit =
    formatearLimpieza(resultado).foreach(println)

  def mostrarError(mensaje: String): Unit =
    println(s"ERROR: $mensaje")

  // Arma todas las líneas del reporte (no imprime)
  def formatearLimpieza(resultado: ResultadoLimpieza): List[String] =
    formatearResumenEjecucion(resultado.resumen) ++ List("") ++
      formatearMotivos(resultado.motivos) ++ List("") ++
      formatearRotas(resultado.rotas) ++ formatearDescartes(resultado.descartes) ++ List("") ++
      formatearEjemplos(resultado.peliculas)

  def formatearResumenEjecucion(resumen: ResumenEjecucion): List[String] =
    val comprobacion = if resumen.cuadra then "cuadra" else "NO CUADRA"
    List(
      "RESUMEN DE EJECUCIÓN",
      separadorAncho,
      f"${"Archivo"}%-26s | ${"Leídos"}%7s | ${"Filas rotas"}%11s | ${"Duplicados"}%10s | " +
        f"${"Corregidos"}%10s | ${"Descartados"}%11s | ${"Válidos finales"}%15s",
      f"${resumen.archivo}%-26s | ${resumen.leidos}%7d | ${resumen.filasRotas}%11d | ${resumen.duplicados}%10d | " +
        f"${resumen.corregidos}%10d | ${resumen.descartados}%11d | ${resumen.validosFinales}%15d",
      separadorAncho,
      s"Válidos finales = ${resumen.validos} sin cambios + ${resumen.corregidos} corregidos",
      s"Comprobación: ${resumen.leidos} leídos = ${resumen.validosFinales} válidos finales + ${resumen.descartados} descartados" +
        s" + ${resumen.filasRotas} filas rotas + ${resumen.duplicados} duplicados ($comprobacion)"
    )

  // Una sección por destino (filas rotas, duplicados, descartados, corregidos)
  def formatearMotivos(motivos: List[Motivo]): List[String] =
    // Proyecto completo: la columna Motivo se ajusta al motivo más largo (mínimo 58 como antes)
    val ancho = (58 :: motivos.map(_.motivo.length)).max
    val linea = "-" * (separadorAncho.length + ancho - 58)
    val encabezado = List(
      "MOTIVOS DE DESCARTE O CORRECCIÓN",
      linea,
      "Motivo".padTo(ancho + 2, ' ') + f" | ${"Registros"}%9s | ${"Regla aplicada"}%-24s | Ejemplo",
      linea
    )
    val secciones = Destino.values.toList.flatMap { destino =>
      destino.titulo :: motivos.filter(_.destino == destino).map(motivo => formatearMotivo(motivo, ancho))
    }
    encabezado ++ secciones :+ linea

  private def formatearMotivo(motivo: Motivo, ancho: Int): String =
    s"  ${motivo.motivo.padTo(ancho, ' ')}" +
      f" | ${motivo.registros}%9d | ${motivo.regla}%-24s | ${motivo.ejemplo.getOrElse("-")}"

  // Cada fila rota con su detalle ("fila N" no cuenta el encabezado)
  private def formatearRotas(rotas: List[FilaRota]): List[String] =
    s"DETALLE DE FILAS ROTAS (${rotas.size})" ::
      conTope(rotas.map(rota => s"  fila ${rota.numero}: ${rota.detalle}"), "  (ninguna)")

  // Cada película descartada con el motivo que trae su Left
  private def formatearDescartes(descartes: List[Descarte]): List[String] =
    s"DETALLE DE DESCARTADOS (${descartes.size})" ::
      conTope(descartes.map(descarte => s"  id '${descarte.id}': ${descarte.regla} -> ${descarte.detalle}"), "  (ninguno)")

  // Muestra hasta maximoDetalle líneas y avisa cuántas no se muestran
  private def conTope(lineas: List[String], siEstaVacia: String): List[String] =
    val restantes = lineas.size - maximoDetalle
    if lineas.isEmpty then List(siEstaVacia)
    else if restantes <= 0 then lineas
    else lineas.take(maximoDetalle) :+ s"  ... y $restantes más"

  // Una película que quedó tal cual y una corregida, para ver cómo queda la case class
  private def formatearEjemplos(peliculas: List[PeliculaLimpia]): List[String] =
    val sinCambios = peliculas.find(!_.fueCorregida).toList.flatMap(limpia => formatearPelicula("Sin cambios", limpia))
    val corregida = peliculas.find(_.fueCorregida).toList.flatMap(limpia => formatearPelicula("Corregida", limpia))
    "EJEMPLOS DE PELÍCULAS LIMPIAS (case class Pelicula)" :: (sinCambios ++ corregida)

  private def formatearPelicula(etiqueta: String, limpia: PeliculaLimpia): List[String] =
    val p = limpia.pelicula
    val nombres = (lista: List[String]) => if lista.isEmpty then "(vacía)" else lista.mkString(", ")
    val correcciones =
      if limpia.correcciones.isEmpty then "ninguna"
      else limpia.correcciones.map(c => s"${c.regla} (${c.detalle})").mkString("; ")
    List(
      s"  $etiqueta -> id ${p.id} | ${p.title}",
      s"      releaseDate = ${texto(p.releaseDate)}, runtime = ${texto(p.runtime)}, budget = ${texto(p.budget)}, " +
        s"revenue = ${texto(p.revenue)}, voteAverage = ${texto(p.voteAverage)}, status = ${texto(p.status)}",
      s"      genres = ${nombres(p.genres.map(_.nombre))} | spokenLanguages = ${nombres(p.spokenLanguages.map(_.codigoIso))}" +
        s" | productionCountries = ${nombres(p.productionCountries.map(_.codigoIso))}" +
        s" | belongsToCollection = ${p.belongsToCollection.map(_.nombre).getOrElse("NULL")}",
      s"      correcciones: $correcciones"
    )

  // None se muestra como NULL, que es como quedará en la base de datos
  private def texto[A](valor: Option[A]): String =
    valor.map(_.toString).getOrElse("NULL")

  // ---------- Proyecto completo: CSV limpios y carga en MySQL ----------

  def mostrarExportacion(limpieza: ResultadoLimpieza, exportacion: ResumenExportacion): Unit =
    formatearExportacion(limpieza, exportacion).foreach(println)

  // Resumen y motivos de la limpieza (como en el avance 2) y después los archivos escritos
  def formatearExportacion(limpieza: ResultadoLimpieza, exportacion: ResumenExportacion): List[String] =
    val total = exportacion.tablas.map(_.filas.toLong).sum
    formatearResumenEjecucion(limpieza.resumen) ++ List("") ++ formatearMotivos(limpieza.motivos) ++ List("") ++
      List(
        s"CSV LIMPIOS EN ${exportacion.carpeta}/ (uno por tabla, en el orden de carga)",
        separador,
        f"${"Tabla"}%-24s | ${"Archivo"}%-28s | ${"Filas"}%10s",
        separador
      ) ++
      exportacion.tablas.map(tabla => f"${tabla.tabla}%-24s | ${tabla.archivo}%-28s | ${tabla.filas}%10d") ++
      List(separador, f"${"Total"}%-24s | ${""}%-28s | $total%10d", "", "NOTAS") ++
      exportacion.notas.map(nota => s"  - $nota")

  // La carga avisa tabla por tabla (calificacion tarda más), así se ve que avanza
  def mostrarInicioCarga(carpeta: String): Unit =
    List(
      s"CARGA EN MYSQL desde $carpeta/ (una tabla tras otra, por lotes, sin hilos)",
      separador,
      f"${"Tabla"}%-24s | ${"Filas CSV"}%10s | ${"Insertadas"}%10s | ${"En la base"}%10s | ${"Tiempo"}%8s | Comprobación",
      separador
    ).foreach(println)

  def mostrarTablaCargada(tabla: TablaCargada): Unit =
    println(formatearTablaCargada(tabla))

  def formatearTablaCargada(tabla: TablaCargada): String =
    val comprobacion = if tabla.cuadra then "cuadra" else "NO CUADRA"
    f"${tabla.tabla}%-24s | ${tabla.filasCsv}%10d | ${tabla.insertadas}%10d | ${tabla.enBase}%10d | ${tabla.segundos}%6.1f s | $comprobacion"

  def mostrarFinCarga(tablas: List[TablaCargada]): Unit =
    val malas = tablas.filterNot(_.cuadra).map(_.tabla)
    List(
      separador,
      f"${"Total"}%-24s | ${tablas.map(_.filasCsv.toLong).sum}%10d | ${tablas.map(_.insertadas.toLong).sum}%10d | " +
        f"${tablas.map(_.enBase).sum}%10d | ${tablas.map(_.segundos).sum}%6.1f s |",
      if malas.isEmpty then s"Las ${tablas.size} tablas cuadran: filas del CSV = insertadas = filas en la base"
      else s"No cuadran: ${malas.mkString(", ")}"
    ).foreach(println)

  // ---------- Avance 1: reglas sobre la colección de prueba ----------

  def mostrarResumen(resumen: ResumenValidacion): Unit =
    formatearResumen(resumen).foreach(println)

  // Arma las líneas del reporte (no imprime)
  def formatearResumen(resumen: ResumenValidacion): List[String] =
    val encabezado = List(
      "RESULTADOS POR REGLA - colección de prueba",
      s"Registros evaluados: ${resumen.totalRegistros}",
      separador,
      f"${"Regla"}%-20s | ${"Columna"}%-21s | ${"Tipo"}%-6s | ${"Válidos"}%7s | ${"Inválidos"}%9s | ${"Total"}%5s",
      separador
    )
    val filasReglas = resumen.resultadosPorRegla.map(formatearRegla)
    val registrosConFallos = resumen.detalles.filter(_.fallos.nonEmpty)
    val pie = List(
      separador,
      s"Registros que cumplen todas las reglas: ${resumen.registrosSinFallos} de ${resumen.totalRegistros}",
      "",
      s"DETALLE DE REGISTROS CON PROBLEMAS (${registrosConFallos.size})"
    )
    encabezado ++ filasReglas ++ pie ++ registrosConFallos.flatMap(formatearDetalle)

  private def formatearRegla(resultado: ResultadoRegla): String =
    f"${resultado.nombre}%-20s | ${resultado.columna}%-21s | ${resultado.tipo}%-6s | " +
      f"${resultado.validos}%7d | ${resultado.invalidos}%9d | ${resultado.total}%5d"

  private def formatearDetalle(detalle: DetalleRegistro): List[String] =
    s"  id ${detalle.id} - ${detalle.titulo}" :: detalle.fallos.map(fallo => s"      * $fallo")
