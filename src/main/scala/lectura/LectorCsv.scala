package lectura

import java.io.File
import kantan.csv.*
import kantan.csv.ops.*
import models.{FilaRota, LecturaCsv, PeliculaCruda}
import scala.io.Codec
import scala.util.{Try, Using}

// Lee el CSV con kantan.csv, fila por fila (asCsvReader), para no cargar los 472 MB de una vez.
// Las filas rotas se apartan con su motivo y el programa sigue.
object LectorCsv:

  // Columnas del dataset en el orden del archivo (BD-02)
  val columnas: List[String] = List(
    "adult", "belongs_to_collection", "budget", "genres", "homepage", "id", "imdb_id", "original_language",
    "original_title", "overview", "popularity", "poster_path", "production_companies", "production_countries",
    "release_date", "revenue", "runtime", "spoken_languages", "status", "tagline", "title", "video",
    "vote_average", "vote_count", "keywords", "cast", "crew", "ratings"
  )

  private val posicion: Map[String, Int] = columnas.zipWithIndex.toMap

  // Separador ; y la primera fila es el encabezado
  private val configuracion: CsvConfiguration = rfc.withHeader.withCellSeparator(';')

  // El archivo está en UTF-8. Sin esto kantan usa la codificación del sistema
  // y con Java 17 en Windows las tildes se leerían mal.
  private given Codec = Codec.UTF8

  // Motivo para apartar una fila: (regla, motivo)
  val motivoColumnas = "fila con un número de columnas distinto de 28"
  val motivos: List[(String, String)] = List("LectorCsv.esFilaCompleta" -> motivoColumnas)

  // Una fila sirve si tiene las 28 columnas
  def esFilaCompleta(celdas: List[String]): Boolean = celdas.size == columnas.size

  // Either: si el archivo no existe, es una carpeta o no se puede leer, se avisa sin que el programa se caiga
  def leerArchivo(ruta: String): Either[String, LecturaCsv] =
    val archivo = File(ruta)
    if !archivo.exists then Left(s"No se encontró el archivo '$ruta'. Copie el dataset en data/ (ver README).")
    else if archivo.isDirectory then Left(s"'$ruta' es una carpeta, no un archivo CSV.")
    else
      Try(leerFuente(archivo)).toEither.left
        .map(_.getMessage)
        .flatten
        .left.map(detalle => s"No se pudo leer '$ruta': $detalle")

  // Lo mismo, pero el CSV viene en un String (se usa en las pruebas)
  def leerTexto(contenido: String): Either[String, LecturaCsv] = leerFuente(contenido)

  // Recorre el CSV una sola vez con foldLeft.
  // Un Left de kantan no es una fila mala sino un error del archivo (no se pudo abrir o la lectura
  // se cortó): ahí se devuelve Left, para no mostrar un resumen con filas que faltan.
  def leerFuente[A: CsvSource](fuente: A): Either[String, LecturaCsv] =
    Using.resource(fuente.asCsvReader[List[String]](configuracion)) { lector =>
      lector
        .foldLeft(Right(Recorrido(0, Nil, Nil)): Either[String, Recorrido]) {
          case (Left(error), _)                  => Left(error)
          case (Right(recorrido), Right(celdas)) => Right(recorrido.agregar(celdas))
          case (Right(recorrido), Left(error))   => Left(describirError(recorrido.leidas, error))
        }
        .map(_.aLectura)
    }

  // Lo que se va juntando en el foldLeft. Las listas se arman al revés y al final se invierten.
  private final case class Recorrido(leidas: Int, completas: List[PeliculaCruda], rotas: List[FilaRota]):

    // Fila de 28 columnas -> PeliculaCruda; si no, se aparta como fila rota
    def agregar(celdas: List[String]): Recorrido =
      val numero = leidas + 1
      if esFilaCompleta(celdas) then copy(leidas = numero, completas = aPeliculaCruda(celdas) :: completas)
      else
        val rota = FilaRota(numero, "LectorCsv.esFilaCompleta", motivoColumnas, describirFragmento(celdas))
        copy(leidas = numero, rotas = rota :: rotas)

    def aLectura: LecturaCsv = LecturaCsv(leidas, completas.reverse, rotas.reverse)

  // Proyecto completo: recorre otra vez el archivo y le pasa a `paso` cada fila de 28 columnas,
  // como una función nombre de columna -> celda. Las filas rotas se saltan (ya se contaron al limpiar).
  // Lo usa ExportadorCsv para ratings, que no se guarda en memoria.
  def recorrerFilas[B](ruta: String, inicial: B)(paso: (B, String => String) => B): Either[String, B] =
    Try(Using.resource(File(ruta).asCsvReader[List[String]](configuracion)) { lector =>
      lector.foldLeft(Right(inicial): Either[String, B]) {
        case (Left(error), _) => Left(error)
        case (Right(estado), Right(celdas)) =>
          if esFilaCompleta(celdas) then
            val fila = celdas.toVector
            Right(paso(estado, nombre => fila(posicion(nombre))))
          else Right(estado)
        case (Right(_), Left(error)) => Left(s"la lectura se cortó (${error.getMessage})")
      }
    }).toEither.left
      .map(_.getMessage)
      .flatten
      .left.map(detalle => s"No se pudo leer '$ruta': $detalle")

  private def describirError(leidas: Int, error: ReadError): String =
    if leidas == 0 then s"no se pudo abrir o leer (${error.getMessage})"
    else s"la lectura se cortó después de la fila $leidas (${error.getMessage})"

  // Para el detalle de la fila rota: cuántas columnas trajo y, si es el comienzo
  // de una película partida, su id (está en la columna 6, como en una fila normal)
  private def describirFragmento(celdas: List[String]): String =
    val id = celdas.lift(posicion("id")).map(_.trim).filter(texto => texto.nonEmpty && texto.forall(_.isDigit))
    val inicio = celdas.headOption.map(_.trim.take(30)).getOrElse("")
    val columnasTexto = if celdas.size == 1 then "1 columna" else s"${celdas.size} columnas"
    s"$columnasTexto, " + id.map(numero => s"id $numero").getOrElse(s"empieza con '$inicio'")

  // Se guardan las columnas que necesita Pelicula.
  // Proyecto completo: ahora también production_companies, keywords, cast y crew.
  // ratings se deja de lado fila por fila (pesa mucho); ExportadorCsv lo lee aparte.
  private def aPeliculaCruda(celdas: List[String]): PeliculaCruda =
    val fila = celdas.toVector
    val celda = (nombre: String) => fila(posicion(nombre))
    PeliculaCruda(
      id = celda("id"),
      imdbId = celda("imdb_id"),
      title = celda("title"),
      releaseDate = celda("release_date"),
      runtime = celda("runtime"),
      budget = celda("budget"),
      revenue = celda("revenue"),
      voteAverage = celda("vote_average"),
      voteCount = celda("vote_count"),
      status = celda("status"),
      genres = celda("genres"),
      spokenLanguages = celda("spoken_languages"),
      belongsToCollection = celda("belongs_to_collection"),
      originalTitle = celda("original_title"),
      originalLanguage = celda("original_language"),
      overview = celda("overview"),
      tagline = celda("tagline"),
      homepage = celda("homepage"),
      posterPath = celda("poster_path"),
      popularity = celda("popularity"),
      adult = celda("adult"),
      video = celda("video"),
      productionCountries = celda("production_countries"),
      productionCompanies = celda("production_companies"),
      keywords = celda("keywords"),
      cast = celda("cast"),
      crew = celda("crew")
    )
