package views

import analisis.AnalisisDescriptivo
import models.{
  AnalisisDatos,
  CalificacionesPorAnio,
  CreditoReparto,
  Descarte,
  DetalleRegistro,
  Destino,
  FilaRota,
  Motivo,
  PeliculaLimpia,
  ResultadoLimpieza,
  ResultadoRegla,
  PasoDml,
  PeliculaValorada,
  ResultadoNoSql,
  ResumenColeccion,
  ResumenEjecucion,
  ResumenExportacion,
  ResumenValidacion,
  TablaCargada,
  TablaScript
}

// Única parte del programa principal que imprime en consola y lee el teclado (las pruebas imprimen su propio reporte)
object ConsolaView:

  private val separador = "-" * 86
  private val separadorAncho = "-" * 112
  // Máximo de filas rotas o descartes que se listan uno por uno (el resto se avisa)
  private val maximoDetalle = 20

  // ---------- Menú principal (Main) ----------

  def mostrarMenu(ruta: String, opciones: List[(String, String)]): Unit =
    (List("", "PROYECTO INTEGRADOR PFR + FBD: BASE DE DATOS DE PELÍCULAS", s"Dataset: $ruta", separador) ++
      opciones.map((numero, texto) => f"$numero%3s. $texto") ++
      List(f"${"0"}%3s. Salir", separador)).foreach(println)

  // None cuando ya no hay entrada (por ejemplo, si se cierra la consola)
  def leerOpcion(): Option[String] =
    Option(scala.io.StdIn.readLine("Opción: ")).map(_.trim)

  def confirmar(pregunta: String): Boolean =
    Option(scala.io.StdIn.readLine(s"$pregunta (s/n): ")).exists(_.trim.toLowerCase.startsWith("s"))

  def mostrarPaso(numero: String, texto: String): Unit =
    List("", "=" * 86, s"PASO $numero: $texto", "=" * 86).foreach(println)

  // Resumen de la opción "todo": None es un paso que no llegó a ejecutarse
  def mostrarResumenPasos(pasos: List[(String, String, Option[Boolean])]): Unit =
    val filas = pasos.map { (numero, texto, estado) =>
      val resultado = estado match
        case Some(true)  => "bien"
        case Some(false) => "con error"
        case None        => "no se ejecutó"
      f"$numero%3s. $texto%-66s $resultado"
    }
    (List("", "RESUMEN", separador) ++ filas ++ List(separador)).foreach(println)

  def mostrarAviso(mensaje: String): Unit =
    println(mensaje)

  def mostrarLineas(lineas: List[String]): Unit =
    lineas.foreach(println)

  // Muestra el resultado o el error y avisa si salió bien (Main lo usa para seguir o detenerse)
  def mostrarResultado[A](resultado: Either[String, A])(mostrar: A => Unit): Boolean =
    resultado match
      case Right(valor) =>
        mostrar(valor)
        true
      case Left(error) =>
        mostrarError(error)
        false

  def mostrarBaseCreada(script: String, sentencias: Int, tablas: List[String], faltan: List[String]): Unit =
    (List(s"Se ejecutaron las $sentencias sentencias de $script", s"La base peliculas_db quedó vacía con ${tablas.size} tablas: ${tablas.mkString(", ")}") ++
      (if faltan.isEmpty then Nil else List(s"Faltan tablas que necesita la carga: ${faltan.mkString(", ")}"))).foreach(println)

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

  // ---------- PFR-05: script SQL de carga ----------

  def mostrarScriptSql(archivo: String, lote: Int, tablas: List[TablaScript]): Unit =
    val encabezado = List(
      s"SCRIPT SQL DE CARGA: $archivo",
      s"($lote filas por INSERT, todo en una transacción, en el orden de las claves foráneas)",
      separador,
      f"${"Orden"}%5s | ${"Tabla"}%-24s | ${"INSERT"}%8s | ${"Filas"}%10s",
      separador
    )
    val filas = tablas.zipWithIndex.map((tabla, indice) =>
      f"${indice + 1}%5d | ${tabla.tabla}%-24s | ${tabla.inserts}%8d | ${tabla.filas}%10d"
    )
    val total = f"${""}%5s | ${"Total"}%-24s | ${tablas.map(_.inserts).sum}%8d | ${tablas.map(_.filas.toLong).sum}%10d"
    (encabezado ++ filas ++ List(separador, total)).foreach(println)

  // ---------- PFR-04: análisis descriptivo ----------

  def mostrarAnalisis(analisis: AnalisisDatos): Unit =
    formatearAnalisis(analisis).foreach(println)

  def formatearAnalisis(analisis: AnalisisDatos): List[String] =
    val numero = AnalisisDescriptivo.formato
    val numericas = analisis.numericas.map { fila =>
      val r = fila.resumen
      f"${fila.columna}%-13s | ${fila.datos}%-9s | ${r.conteo}%6d | ${numero(r.minimo)}%10s | ${numero(r.maximo)}%13s | " +
        f"${numero(r.media)}%13s | ${numero(r.mediana)}%12s | ${numero(r.desviacion)}%13s"
    }
    val categoricas = analisis.categoricas.map(fila =>
      f"${fila.columna}%-18s | ${fila.valor}%-16s | ${fila.frecuencia}%10d | ${fila.porcentaje}%9.1f %%"
    )
    val atipicos = analisis.atipicos.map { fila =>
      val rango = s"[${numero(fila.limiteInferior)}, ${numero(fila.limiteSuperior)}]"
      f"${fila.columna}%-13s | $rango%-24s | ${fila.cantidad}%9d | ${fila.ejemplo}"
    }
    List(
      "ESTADÍSTICAS DE COLUMNAS NUMÉRICAS",
      "crudos = las 3 480 filas completas del CSV (con duplicados y ceros); depurados = las 3 402 películas limpias",
      separadorAncho,
      f"${"Columna"}%-13s | ${"Datos"}%-9s | ${"Conteo"}%6s | ${"Mín."}%10s | ${"Máx."}%13s | ${"Media"}%13s | ${"Mediana"}%12s | ${"Desv. est."}%13s",
      separadorAncho
    ) ++ numericas ++ List(separadorAncho, "", "FRECUENCIAS DE COLUMNAS CATEGÓRICAS", separador,
      f"${"Columna"}%-18s | ${"Valor"}%-16s | ${"Frecuencia"}%10s | ${"Porcentaje"}%11s", separador) ++
      categoricas ++ List(separador, "", "VALORES ATÍPICOS EN LOS DATOS DEPURADOS (fuera de Q1 - 1,5·RIC y Q3 + 1,5·RIC)",
      separadorAncho, f"${"Columna"}%-13s | ${"Rango normal"}%-24s | ${"Atípicos"}%9s | Caso más extremo", separadorAncho) ++
      atipicos :+ separadorAncho

  // ---------- PFR-06: consultas desde Scala ----------

  def formatearExplotacion(
      valoradas: Either[String, List[PeliculaValorada]],
      reparto: Either[String, List[CreditoReparto]],
      porAnio: Either[String, List[CalificacionesPorAnio]],
      sagas: Either[String, List[ResumenColeccion]],
      dml: Either[String, List[PasoDml]]
  ): List[String] =
    // Si una consulta falla, se muestra el error y las demás siguen
    def seccion[A](titulo: String, resultado: Either[String, List[A]], encabezado: String)(fila: A => String): List[String] =
      List("", titulo, separador) ++ resultado.fold(error => List(s"  ERROR: $error"), filas => encabezado :: filas.map(fila))
    List("CONSULTAS A peliculas_db DESDE SCALA (doobie + pool HikariCP)") ++
      seccion("1. SELECT con filtro y orden: mejor nota de TMDB (al menos 1000 votos) -> PeliculaValorada", valoradas,
        f"  ${"id"}%6s | ${"Título"}%-40s | ${"Año"}%4s | ${"Nota"}%4s | ${"Votos"}%6s") { p =>
        f"  ${p.id}%6d | ${p.titulo.take(40)}%-40s | ${p.anio.fold("-")(_.toString)}%4s | ${p.nota}%4s | ${p.votos}%6d"
      } ++
      seccion("2. JOIN: reparto principal de The Dark Knight -> CreditoReparto", reparto,
        f"  ${"Orden"}%5s | ${"Actor"}%-24s | Personaje") { c =>
        f"  ${c.orden}%5d | ${c.actor}%-24s | ${c.personaje.getOrElse("(sin nombre)")}"
      } ++
      seccion("3. Agregación: calificaciones de los usuarios por año -> CalificacionesPorAnio", porAnio,
        f"  ${"Año"}%4s | ${"Calificaciones"}%14s | ${"Promedio"}%8s") { a =>
        f"  ${a.anio}%4d | ${a.calificaciones}%14d | ${a.notaPromedio}%8s"
      } ++
      seccion("4. JOIN + GROUP BY + HAVING: sagas con al menos 5 películas -> ResumenColeccion", sagas,
        f"  ${"Colección"}%-42s | ${"Películas"}%9s | ${"Nota"}%5s | Primer estreno") { s =>
        f"  ${s.coleccion}%-42s | ${s.peliculas}%9d | ${s.notaPromedio.fold("-")(_.toString)}%5s | ${s.estreno.fold("-")(_.toString)}"
      } ++
      seccion("5-7. INSERT, UPDATE y DELETE en una transacción (la base queda como estaba) -> PasoDml", dml,
        f"  ${"Sentencia"}%-58s | ${"Filas"}%5s | Calificación después") { paso =>
        val estado = paso.estado.fold("-")(c => s"película ${c.peliculaId}, usuario ${c.userId}, rating ${c.rating}")
        f"  ${paso.sentencia.take(58)}%-58s | ${paso.filasAfectadas}%5d | $estado"
      }

  // ---------- BD-11: prueba NoSQL en MongoDB ----------

  def mostrarNoSql(base: String, resultado: ResultadoNoSql): Unit =
    val operaciones = resultado.operaciones.flatMap { operacion =>
      List("", s"OPERACIÓN ${operacion.numero}: ${operacion.tipo.toUpperCase}", separador) ++
        operacion.sentencia.split("\n").map(linea => s"> $linea").toList ++ ("Resultado:" :: operacion.resultado.map("  " + _))
    }
    (List(s"PRUEBA DE CONCEPTO NoSQL: MongoDB, base $base, colección peliculas", separador,
      "Documento de ejemplo (db.peliculas.findOne({ _id: 155 })):") ++ resultado.ejemplo.split("\n").toList ++ operaciones)
      .foreach(println)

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
