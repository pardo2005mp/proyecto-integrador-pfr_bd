package pruebas

import controllers.LimpiezaController
import lectura.{ConversorPelicula, LectorCsv}
import models.{Coleccion, Descarte, Genero, LecturaCsv, Pais, PeliculaCruda, ResumenEjecucion}
import utils.LimpiezaJson

import java.io.{IOException, Reader, StringReader}
import java.time.LocalDate

// Pruebas del avance 2: lectura con kantan.csv, conversión a Pelicula y resumen.
// Usan data/muestra.csv (19 filas reales), filas reales copiadas del dataset completo
// y algunos casos construidos (se indica cuáles).
// Se corre con: sbt "runMain pruebas.PruebasLimpieza"
object PruebasLimpieza:

  import PruebasReglas.{cumple, igual, mostrar}

  def main(args: Array[String]): Unit =
    val casos = casosLectura ++ casosConversion ++ casosResumen
    casos.foreach(mostrar)
    val fallidos = casos.filterNot(_.aprobado)
    println(s"\n${casos.size} comprobaciones: ${casos.size - fallidos.size} correctas, ${fallidos.size} fallidas")
    assert(fallidos.isEmpty, s"Fallaron: ${fallidos.map(caso => s"${caso.funcion}(${caso.entrada})").mkString("; ")}")

  // ---------- Datos ----------

  // Fila 1838 del dataset (id 161). belongs_to_collection trae "Ocean's Collection" con apóstrofo:
  // si se cambiara ' por " sin más, ese JSON se rompería.
  // Proyecto completo: keywords, cast y crew van recortados a sus primeros elementos (en el dataset son
  // mucho más largos). También la usa PruebasExportacion.
  val oceansEleven = PeliculaCruda(
    id = "161".padTo(100, ' '),
    imdbId = "tt0240772",
    title = "Ocean's Eleven".padTo(72, ' '),
    releaseDate = "2001-12-07",
    runtime = "116",
    budget = "85000000",
    revenue = "450717150",
    voteAverage = "7.2",
    voteCount = "3857",
    status = "Released",
    genres = "[{'id': 53, 'name': 'Thriller'}, {'id': 80, 'name': 'Crime'}]",
    spokenLanguages = "[{'iso_639_1': 'it', 'name': 'Italiano'}, {'iso_639_1': 'en', 'name': 'English'}]",
    belongsToCollection = "{'id': 304, 'name': \"Ocean's Collection\", 'poster_path': '/rMWeMGBftk6IxNW5mJVH8ZXAvuq.jpg', " +
      "'backdrop_path': '/vxmFb03PyjycekffLqXqFibbCzx.jpg'}",
    originalTitle = "Ocean's Eleven".padTo(72, ' '),
    originalLanguage = "en",
    popularity = "12.114932".padTo(100, ' '),
    adult = "False",
    video = "False",
    productionCountries = "[{'iso_3166_1': 'US', 'name': 'United States of America'}]",
    productionCompanies = "[{'name': 'Village Roadshow Pictures', 'id': 79}, {'name': 'Section Eight', 'id': 129}, " +
      "{'name': 'NPV Entertainment', 'id': 172}, {'name': 'Jerry Weintraub Productions', 'id': 2596}, " +
      "{'name': 'Warner Bros.', 'id': 6194}, {'name': 'WV Films II', 'id': 24939}]",
    keywords = "[{'id': 378, 'name': 'prison'}, {'id': 3430, 'name': 'pickpocket'}, {'id': 3688, 'name': 'strip club'}]",
    cast = "[{'cast_id': 11, 'character': 'Danny Ocean', 'credit_id': '52fe4220c3a36847f8006167', 'gender': 2, " +
      "'id': 1461, 'name': 'George Clooney', 'order': 0, 'profile_path': '/esyiULfB7kSrhgzBkLamjsTTKEg.jpg'}, " +
      "{'cast_id': 12, 'character': 'Rusty Ryan', 'credit_id': '52fe4220c3a36847f800616b', 'gender': 2, " +
      "'id': 287, 'name': 'Brad Pitt', 'order': 1, 'profile_path': '/ejYIW1enUcGJ9GS3Bs34mtONwWS.jpg'}]",
    crew = "[{'credit_id': '52fe4220c3a36847f800615d', 'department': 'Production', 'gender': 1, 'id': 495, " +
      "'job': 'Casting', 'name': 'Debra Zane', 'profile_path': None}, {'credit_id': '566feaa1925141500100c317', " +
      "'department': 'Production', 'gender': 1, 'id': 494, 'job': 'Casting Associate', 'name': 'Terri Taylor', " +
      "'profile_path': None}]"
  )

  // production_countries del id 168742 (fila 2080): "Lao People's Democratic Republic" va entre comillas dobles
  private val paisesTheRocket =
    "[{'iso_3166_1': 'AU', 'name': 'Australia'}, {'iso_3166_1': 'LA', 'name': \"Lao People's Democratic Republic\"}, " +
      "{'iso_3166_1': 'TH', 'name': 'Thailand'}]"

  // CSV construido para probar el lector: encabezado, una fila completa y dos pedazos,
  // como quedan las películas partidas por un salto de línea sin comillas en overview.
  // El primer pedazo tiene 10 columnas y el id en la columna 6 (igual que en el dataset).
  private val csvConFilasRotas: String =
    val encabezado = LectorCsv.columnas.mkString(";")
    val completa = LectorCsv.columnas.map(columna => if columna == "id" then "100" else "x").mkString(";")
    val inicioPartida = List("False", "", "0", "[]", "", "108869", "tt0000000", "en", "Título", "comienzo del overview")
    s"$encabezado\n$completa\n${inicioPartida.mkString(";")}\nmitad del overview\nresto del overview;1963-07-31\n"

  // Reader que entrega el texto y al final falla, como un archivo que se corta a mitad de la lectura
  private def lectorQueFalla(texto: String): Reader =
    new Reader:
      private val fuente = StringReader(texto)
      override def read(destino: Array[Char], desde: Int, cantidad: Int): Int =
        val leidos = fuente.read(destino, desde, cantidad)
        if leidos == -1 then throw IOException("se desconectó el disco [construido]") else leidos
      override def close(): Unit = fuente.close()

  private lazy val lecturaMuestra: Either[String, LecturaCsv] = LectorCsv.leerArchivo("data/muestra.csv")

  // Busca una fila de muestra.csv por id
  private def filaMuestra(id: String): Option[PeliculaCruda] =
    lecturaMuestra.toOption.flatMap(_.filas.find(_.id.trim == id))

  // ---------- Lectura del CSV ----------

  def casosLectura: List[CasoPrueba] =
    val lecturaConstruida = LectorCsv.leerTexto(csvConFilasRotas)
    List(
      igual(
        "leerArchivo",
        "data/muestra.csv (filas leídas, completas, rotas)",
        lecturaMuestra.map(lectura => (lectura.leidas, lectura.filas.size, lectura.rotas.size)),
        Right((19, 19, 0))
      ),
      igual(
        "leerTexto",
        "CSV construido: 1 fila completa + 3 pedazos (filas leídas, completas, rotas)",
        lecturaConstruida.map(lectura => (lectura.leidas, lectura.filas.size, lectura.rotas.size)),
        Right((4, 1, 3))
      ),
      igual(
        "leerTexto",
        "detalle de las filas rotas del CSV construido (el primer pedazo trae el id)",
        lecturaConstruida.map(_.rotas.map(rota => (rota.numero, rota.detalle))),
        Right(
          List(
            (2, "10 columnas, id 108869"),
            (3, "1 columna, empieza con 'mitad del overview'"),
            (4, "2 columnas, empieza con 'resto del overview'")
          )
        )
      ),
      cumple("leerArchivo", "\"data/no-existe.csv\" [construida]", LectorCsv.leerArchivo("data/no-existe.csv"))(_.isLeft),
      cumple("leerArchivo", "\"data\" (es una carpeta)", LectorCsv.leerArchivo("data"))(
        _.left.exists(_.contains("es una carpeta"))
      ),
      cumple(
        "leerFuente",
        "lectura que se corta a mitad (Reader que falla) [construida]: Left y no un resumen a medias",
        LectorCsv.leerFuente(lectorQueFalla(csvConFilasRotas))
      )(_.left.exists(_.contains("se desconectó el disco"))),
      igual("esFilaCompleta", "28 celdas", LectorCsv.esFilaCompleta(List.fill(28)("x")), true),
      igual("esFilaCompleta", "10 celdas (como los 7 pedazos de 10 columnas del dataset)", LectorCsv.esFilaCompleta(List.fill(10)("x")), false)
    )

  // ---------- Conversión a Pelicula ----------

  def casosConversion: List[CasoPrueba] =
    val ocean = ConversorPelicula.convertir(oceansEleven)
    val avatar = filaMuestra("100287").map(ConversorPelicula.convertir)
    val fromAbove = filaMuestra("106136").map(ConversorPelicula.convertir)
    val nazis = filaMuestra("100089").map(ConversorPelicula.convertir)
    // Nombre de 100 000 caracteres: con el patrón de antes daba StackOverflowError
    val generoLargo = s"[{'id': 35, 'name': '${"A" * 100000}'}]"
    List(
      igual(
        "convertir",
        "Ocean's Eleven [id 161] (título, fecha, colección, correcciones)",
        ocean.map(limpia => (limpia.pelicula.title, limpia.pelicula.releaseDate, limpia.pelicula.belongsToCollection, limpia.correcciones)),
        Right(
          (
            "Ocean's Eleven",
            Some(LocalDate.of(2001, 12, 7)),
            Some(Coleccion(304, "Ocean's Collection", Some("/rMWeMGBftk6IxNW5mJVH8ZXAvuq.jpg"), Some("/vxmFb03PyjycekffLqXqFibbCzx.jpg"))),
            Nil
          )
        )
      ),
      igual(
        "convertir",
        "Ocean's Eleven [id 161] (géneros, budget, popularity)",
        ocean.map(limpia => (limpia.pelicula.genres, limpia.pelicula.budget, limpia.pelicula.popularity)),
        Right((List(Genero(53, "Thriller"), Genero(80, "Crime")), Some(85000000L), Some(12.114932)))
      ),
      igual(
        "validarPaises",
        "production_countries del id 168742 (apóstrofo dentro de comillas dobles)",
        LimpiezaJson.validarPaises(paisesTheRocket),
        Right(List(Pais("AU", "Australia"), Pais("LA", "Lao People's Democratic Republic"), Pais("TH", "Thailand")))
      ),
      cumple(
        "validarPaises",
        "lista cortada [construida]",
        LimpiezaJson.validarPaises("[{'iso_3166_1': 'US', 'name': 'United Sta")
      )(_.isLeft),
      igual(
        "validarGeneros",
        "nombre de 100 000 caracteres [construida] (largo del nombre leído)",
        LimpiezaJson.validarGeneros(generoLargo).map(_.map(_.nombre.length)),
        Right(List(100000))
      ),
      igual(
        "convertir",
        "My Avatar and Me [id 100287] (reglas que corrigieron algo)",
        avatar.map(_.map(_.correcciones.map(_.regla))),
        Some(Right(List("limpiarBudget", "limpiarRevenue", "validarDuracion", "validarCalificacion")))
      ),
      igual(
        "convertir",
        "My Avatar and Me [id 100287] (budget, revenue, runtime, voteAverage quedan NULL)",
        avatar.map(_.map(limpia => (limpia.pelicula.budget, limpia.pelicula.revenue, limpia.pelicula.runtime, limpia.pelicula.voteAverage))),
        Some(Right((None, None, None, None)))
      ),
      igual(
        "convertir",
        "From Above [id 106136] status 'Post Pro' (estado y corrección de normalizarEstado)",
        fromAbove.map(_.map { limpia =>
          (limpia.pelicula.status, limpia.correcciones.filter(_.regla == "normalizarEstado").map(_.detalle))
        }),
        Some(Right((Some("Post Production"), List("'Post Pro' -> 'Post Production'"))))
      ),
      igual(
        "convertir",
        "Nazis at the Center of the Earth [id 100089] genres cortado: se quedan los 5 géneros completos (y correcciones)",
        nazis.map(_.map(limpia => (limpia.pelicula.genres, limpia.correcciones.map(_.regla)))),
        Some(
          Right(
            (
              List(Genero(12, "Adventure"), Genero(27, "Horror"), Genero(28, "Action"), Genero(53, "Thriller"), Genero(878, "Science Fiction")),
              List("limpiarBudget", "limpiarRevenue", "validarGeneros")
            )
          )
        )
      ),
      igual(
        "convertir",
        "id \"1963-07-31\" (pedazo de la fila partida del id 108869) [construida a partir de Ocean's Eleven]",
        ConversorPelicula.convertir(oceansEleven.copy(id = "1963-07-31")),
        Left(Descarte("1963-07-31", "validarId", ConversorPelicula.motivoIdInvalido, "id no numérico: '1963-07-31'"))
      ),
      igual(
        "convertir",
        "título solo con espacios [construida a partir de Ocean's Eleven]",
        ConversorPelicula.convertir(oceansEleven.copy(title = " " * 72)),
        Left(Descarte("161", "normalizarTitulo", ConversorPelicula.motivoSinTitulo, "título vacío"))
      )
    )

  // ---------- Resumen de ejecución ----------

  def casosResumen: List[CasoPrueba] =
    val muestra = lecturaMuestra.map(lectura => LimpiezaController.limpiar("muestra.csv", lectura))
    val construido = LectorCsv.leerTexto(csvConFilasRotas).map(lectura => LimpiezaController.limpiar("construido.csv", lectura))
    val lecturaDe = (filas: List[PeliculaCruda]) => LecturaCsv(filas.size, filas, Nil)
    val mismaFilaDosVeces = LimpiezaController.limpiar("x.csv", lecturaDe(List(oceansEleven, oceansEleven)))
    val idConCero = LimpiezaController.limpiar("x.csv", lecturaDe(List(oceansEleven, oceansEleven.copy(id = "0161"))))
    val primeraInvalida =
      LimpiezaController.limpiar("x.csv", lecturaDe(List(oceansEleven.copy(title = ""), oceansEleven)))
    List(
      igual(
        "limpiar",
        "data/muestra.csv (leídos, rotas, duplicados, válidos, corregidos, descartados)",
        muestra.map(r => (r.resumen.leidos, r.resumen.filasRotas, r.resumen.duplicados, r.resumen.validos, r.resumen.corregidos, r.resumen.descartados)),
        Right((19, 0, 1, 1, 17, 0))
      ),
      igual(
        "limpiar",
        "data/muestra.csv: ids que quedan sin ninguna corrección",
        muestra.map(_.peliculas.filterNot(_.fueCorregida).map(_.pelicula.id)),
        Right(List(100))
      ),
      cumple("cuadra", "data/muestra.csv: leídos = válidos finales + descartados + rotas + duplicados", muestra.map(_.resumen))(
        _.exists(_.cuadra)
      ),
      igual(
        "cuadra",
        "resumen que no cuadra [construido]: 10 leídos y solo 5 repartidos",
        ResumenEjecucion("x.csv", 10, 1, 1, 1, 1, 1).cuadra,
        false
      ),
      igual(
        "limpiar",
        "CSV construido (leídos, filas rotas, válidos finales)",
        construido.map(r => (r.resumen.leidos, r.resumen.filasRotas, r.resumen.validosFinales)),
        Right((4, 3, 1))
      ),
      igual(
        "limpiar",
        "la misma fila dos veces [construida] (duplicados, válidos finales)",
        (mismaFilaDosVeces.resumen.duplicados, mismaFilaDosVeces.resumen.validosFinales),
        (1, 1)
      ),
      igual(
        "limpiar",
        "ids '161' y '0161' [construida]: es el mismo id (duplicados, válidos finales)",
        (idConCero.resumen.duplicados, idConCero.resumen.validosFinales),
        (1, 1)
      ),
      igual(
        "limpiar",
        "primera copia sin título y segunda bien [construida] (descartados, duplicados, válidos finales)",
        (primeraInvalida.resumen.descartados, primeraInvalida.resumen.duplicados, primeraInvalida.resumen.validosFinales),
        (1, 0, 1)
      ),
      igual(
        "tabla de motivos",
        "data/muestra.csv: tiene las 20 filas del catálogo y ninguna de más",
        muestra.map(_.motivos.size),
        Right(20)
      ),
      igual(
        "tabla de motivos",
        "data/muestra.csv: registros por regla",
        muestra.map(_.motivos.filter(_.registros > 0).map(motivo => (motivo.regla, motivo.registros))),
        Right(
          List(
            "marcarDuplicados" -> 1,
            "limpiarBudget" -> 14,
            "limpiarRevenue" -> 15,
            "validarFecha" -> 2,
            "validarDuracion" -> 4,
            "validarCalificacion" -> 3,
            "normalizarEstado" -> 2,
            "normalizarEstado" -> 1,
            "validarImdbId" -> 1,
            "validarGeneros" -> 2,
            "validarIdiomas" -> 2,
            "validarColeccion" -> 2,
            "validarReparto" -> 2
          )
        )
      )
    )
