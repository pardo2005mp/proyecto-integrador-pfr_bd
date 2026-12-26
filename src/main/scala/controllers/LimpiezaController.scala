package controllers

import java.io.File
import lectura.{ConversorPelicula, LectorCsv}
import models.{Descarte, Destino, LecturaCsv, Motivo, PeliculaLimpia, ResultadoLimpieza, ResumenEjecucion}
import utils.Validaciones

// Avance 2: lee el dataset, limpia cada película, quita duplicados y arma el resumen
object LimpiezaController:

  val motivoDuplicado = "id repetido: se queda la primera aparición"

  // Todos los motivos posibles en el orden de la tabla; empiezan en 0
  private val catalogoMotivos: List[Motivo] =
    LectorCsv.motivos.map((regla, motivo) => Motivo(Destino.Apartada, motivo, regla, 0, None)) ++
      List(Motivo(Destino.Duplicada, motivoDuplicado, "marcarDuplicados", 0, None)) ++
      ConversorPelicula.motivosDescarte.map((regla, motivo) => Motivo(Destino.Descartada, motivo, regla, 0, None)) ++
      ConversorPelicula.motivosCorreccion.map((regla, motivo) => Motivo(Destino.Corregida, motivo, regla, 0, None))

  // Lee el archivo y lo limpia; Left si el archivo no se pudo leer
  def procesarArchivo(ruta: String): Either[String, ResultadoLimpieza] =
    LectorCsv.leerArchivo(ruta).map(lectura => limpiar(File(ruta).getName, lectura))

  // Parte pura: recibe lo que se leyó y devuelve el resultado (se puede probar sin archivo)
  def limpiar(archivo: String, lectura: LecturaCsv): ResultadoLimpieza =
    // 1. Cada fila completa se convierte: Left = descartada (con su motivo), Right = película limpia
    val resultados = lectura.filas.map(ConversorPelicula.convertir)
    val descartes = resultados.collect { case Left(descarte) => descarte }
    val convertidas = resultados.collect { case Right(limpia) => limpia }

    // 2. Duplicados con la regla del avance 1 (marcarDuplicados usa foldLeft), sobre el id ya
    //    validado: así "0161" y "161" cuentan como el mismo id. Se queda la primera aparición.
    val marcadas = convertidas.zip(Validaciones.marcarDuplicados(convertidas.map(_.pelicula.id.toString)))
    val unicas = marcadas.collect { case (limpia, Right(_)) => limpia }
    val idsRepetidos = marcadas.collect { case (limpia, Left(_)) => limpia.pelicula.id.toString }

    // 3. Cuántas quedaron tal cual y cuántas se corrigieron, en una sola pasada
    val (validas, corregidas) = unicas.foldLeft((0, 0)) { case ((sinCambios, conCambios), limpia) =>
      if limpia.fueCorregida then (sinCambios, conCambios + 1) else (sinCambios + 1, conCambios)
    }

    val resumen = ResumenEjecucion(
      archivo = archivo,
      leidos = lectura.leidas,
      filasRotas = lectura.rotas.size,
      duplicados = idsRepetidos.size,
      validos = validas,
      corregidos = corregidas,
      descartados = descartes.size
    )
    val motivos = contarMotivos(lectura, idsRepetidos, descartes, unicas)
    ResultadoLimpieza(resumen, motivos, unicas, lectura.rotas, descartes)

  // Tabla de motivos: cada aparición suma 1 a su motivo y se guarda el primer ejemplo
  private def contarMotivos(
      lectura: LecturaCsv,
      idsRepetidos: List[String],
      descartes: List[Descarte],
      limpias: List[PeliculaLimpia]
  ): List[Motivo] =
    val apariciones: List[((Destino, String, String), String)] =
      lectura.rotas.map(rota => ((Destino.Apartada, rota.motivo, rota.regla), s"fila ${rota.numero}")) ++
        idsRepetidos.map(id => ((Destino.Duplicada, motivoDuplicado, "marcarDuplicados"), s"id $id")) ++
        descartes.map(descarte => ((Destino.Descartada, descarte.motivo, descarte.regla), s"id ${descarte.id}")) ++
        limpias.flatMap { limpia =>
          limpia.correcciones.map(correccion =>
            ((Destino.Corregida, correccion.motivo, correccion.regla), s"id ${limpia.pelicula.id}")
          )
        }

    val conteo = apariciones.foldLeft(Map.empty[(Destino, String, String), (Int, String)]) {
      case (acumulado, (clave, ejemplo)) =>
        val (registros, primerEjemplo) = acumulado.getOrElse(clave, (0, ejemplo))
        acumulado.updated(clave, (registros + 1, primerEjemplo))
    }

    // Se respeta el orden del catálogo; si apareciera un motivo que no está, va al final
    val claves = catalogoMotivos.map(motivo => (motivo.destino, motivo.motivo, motivo.regla))
    val nuevos = conteo.keys.filterNot(claves.contains).toList
    (claves ++ nuevos).map { case clave @ (destino, motivo, regla) =>
      val (registros, ejemplo) = conteo.get(clave).map((n, e) => (n, Some(e))).getOrElse((0, None))
      Motivo(destino, motivo, regla, registros, ejemplo)
    }
