package exportacion

import java.io.File
import kantan.csv.*
import kantan.csv.ops.*
import lectura.LectorCsv
import models.{Coleccion, Idioma, Pelicula, Persona, ResumenExportacion, TablaExportada}
import utils.{LimpiezaJson, Validaciones}
import scala.io.Codec
import scala.util.{Try, Using}

// Proyecto completo: escribe el dataset ya limpio en un CSV por tabla del modelo lógico.
// Las tablas se escriben una después de otra y fila por fila (sin hilos).
// En los CSV: NULL = celda vacía, booleanos = 1/0, fechas = AAAA-MM-DD, decimales con punto.
object ExportadorCsv:

  private given Codec = Codec.UTF8

  // Una tabla con sus filas ya pasadas a texto. Las columnas son las de sql/01_crear_base.sql
  final case class Tabla(nombre: String, columnas: List[String], filas: List[List[String]])

  // Orden de carga: primero las tablas a las que otras apuntan con su clave foránea
  val ordenDeCarga: List[String] = List(
    "idioma", "pais", "genero", "compania", "palabra_clave", "coleccion", "persona", "usuario",
    "pelicula", "pelicula_genero", "pelicula_compania", "pelicula_pais", "pelicula_idioma",
    "pelicula_palabra_clave", "actuacion", "trabajo", "calificacion"
  )

  private val columnasPelicula = List(
    "id", "imdb_id", "title", "original_title", "original_language", "overview", "tagline", "homepage",
    "poster_path", "release_date", "runtime", "budget", "revenue", "popularity", "vote_average", "vote_count",
    "status", "adult", "video", "coleccion_id"
  )

  private val columnasCalificacion = List("pelicula_id", "user_id", "rating", "timestamp")

  // Escribe las 17 tablas en la carpeta. rutaDataset hace falta para ratings (segunda pasada)
  def exportar(rutaDataset: String, peliculas: List[Pelicula], carpeta: String): Either[String, ResumenExportacion] =
    val destino = File(carpeta)
    crearCarpeta(destino).flatMap { _ =>
      // 1. Las 15 tablas que salen de las películas, una por una (si una falla, se para)
      val escritas = armarTablas(peliculas).foldLeft(Right(Nil): Either[String, List[TablaExportada]]) {
        (acumulado, tabla) => acumulado.flatMap(lista => escribirTabla(destino, tabla).map(_ :: lista))
      }
      // 2. calificacion se escribe mientras se lee el dataset otra vez; al final, usuario
      escritas.flatMap { tablas =>
        exportarCalificaciones(rutaDataset, peliculas.map(_.id).toSet, File(destino, "calificacion.csv")).flatMap { pasada =>
          val usuarios = Tabla("usuario", List("user_id"), pasada.usuarios.toList.sorted.map(id => List(id.toString)))
          escribirTabla(destino, usuarios).map { tablaUsuarios =>
            val todas = tablaUsuarios :: TablaExportada("calificacion", "calificacion.csv", pasada.filas) :: tablas
            ResumenExportacion(carpeta, ordenDeCarga.flatMap(nombre => todas.find(_.tabla == nombre)), notas(peliculas, pasada))
          }
        }
      }
    }

  // ---------- Armar las filas (parte pura, se puede probar sin archivos) ----------

  def armarTablas(peliculas: List[Pelicula]): List[Tabla] =
    List(
      Tabla("idioma", List("iso_639_1", "name"), idiomas(peliculas).map(idioma => List(idioma.codigoIso, idioma.nombre.trim))),
      Tabla(
        "pais",
        List("iso_3166_1", "name"),
        catalogo(peliculas.flatMap(_.productionCountries))(_.codigoIso)(primera).map(pais => List(pais.codigoIso, pais.nombre))
      ),
      Tabla(
        "genero",
        List("id", "name"),
        catalogo(peliculas.flatMap(_.genres))(_.id)(primera).map(genero => List(genero.id.toString, genero.nombre))
      ),
      Tabla(
        "compania",
        List("id", "name"),
        catalogo(peliculas.flatMap(_.productionCompanies))(_.id)(primera).map(compania => List(compania.id.toString, compania.nombre))
      ),
      Tabla(
        "palabra_clave",
        List("id", "name"),
        catalogo(peliculas.flatMap(_.keywords))(_.id)(primera).map(palabra => List(palabra.id.toString, palabra.nombre))
      ),
      Tabla(
        "coleccion",
        List("id", "name", "poster_path", "backdrop_path"),
        catalogo(peliculas.flatMap(_.belongsToCollection))(_.id)(completarColeccion).map { coleccion =>
          List(coleccion.id.toString, coleccion.nombre, texto(coleccion.posterPath), texto(coleccion.backdropPath))
        }
      ),
      Tabla(
        "persona",
        List("id", "name", "gender", "profile_path"),
        catalogo(personas(peliculas))(_.id)(completarPersona).map { persona =>
          List(persona.id.toString, persona.nombre, persona.genero.toString, texto(persona.fotoPerfil))
        }
      ),
      Tabla("pelicula", columnasPelicula, peliculas.map(filaPelicula)),
      Tabla("pelicula_genero", List("pelicula_id", "genero_id"), pares(peliculas)(_.genres.map(_.id.toString))),
      Tabla("pelicula_compania", List("pelicula_id", "compania_id"), pares(peliculas)(_.productionCompanies.map(_.id.toString))),
      Tabla("pelicula_pais", List("pelicula_id", "iso_3166_1"), pares(peliculas)(_.productionCountries.map(_.codigoIso))),
      Tabla("pelicula_idioma", List("pelicula_id", "iso_639_1"), pares(peliculas)(_.spokenLanguages.map(_.codigoIso))),
      Tabla("pelicula_palabra_clave", List("pelicula_id", "palabra_clave_id"), pares(peliculas)(_.keywords.map(_.id.toString))),
      Tabla(
        "actuacion",
        List("credit_id", "pelicula_id", "persona_id", "cast_id", "character_name", "cast_order"),
        peliculas
          .flatMap { pelicula =>
            pelicula.cast.map { actuacion =>
              List(actuacion.creditId, pelicula.id.toString, actuacion.persona.id.toString, actuacion.castId.toString,
                texto(actuacion.personaje), actuacion.orden.toString)
            }
          }
          .distinctBy(_.head) // credit_id es la clave: si se repitiera, se queda la primera
      ),
      Tabla(
        "trabajo",
        List("credit_id", "pelicula_id", "persona_id", "department", "job"),
        peliculas
          .flatMap { pelicula =>
            pelicula.crew.map { trabajo =>
              List(trabajo.creditId, pelicula.id.toString, trabajo.persona.id.toString, trabajo.departamento, trabajo.cargo)
            }
          }
          .distinctBy(_.head)
      )
    )

  // Junta las apariciones de un mismo id (groupBy respeta el orden en que aparecen):
  // `unir` decide qué queda; el resultado va ordenado por la clave
  private def catalogo[A, K: Ordering](elementos: List[A])(clave: A => K)(unir: (A, A) => A): List[A] =
    elementos.groupBy(clave).values.map(_.reduceLeft(unir)).toList.sortBy(clave)

  // Géneros, países, compañías y palabras clave: el mismo id siempre trae el mismo nombre
  private def primera[A](primeraAparicion: A, siguiente: A): A = primeraAparicion

  // Una colección cortada en una película puede venir completa en otra: se completan las imágenes
  private def completarColeccion(primeraAparicion: Coleccion, siguiente: Coleccion): Coleccion =
    primeraAparicion.copy(
      posterPath = primeraAparicion.posterPath.orElse(siguiente.posterPath),
      backdropPath = primeraAparicion.backdropPath.orElse(siguiente.backdropPath)
    )

  // Persona: se queda la primera aparición; si no traía foto, se toma la de la siguiente que sí tenga
  private def completarPersona(primeraAparicion: Persona, siguiente: Persona): Persona =
    primeraAparicion.copy(fotoPerfil = primeraAparicion.fotoPerfil.orElse(siguiente.fotoPerfil))

  // Primero el reparto y después el equipo técnico de cada película, en el orden del dataset
  private def personas(peliculas: List[Pelicula]): List[Persona] =
    peliculas.flatMap(pelicula => pelicula.cast.map(_.persona) ++ pelicula.crew.map(_.persona))

  // Idiomas de spoken_languages (si un código no trae nombre, queda vacío = NULL)
  // más los de original_language que no aparecen en spoken_languages (ej. 'ab'), también sin nombre
  private def idiomas(peliculas: List[Pelicula]): List[Idioma] =
    val hablados = catalogo(peliculas.flatMap(_.spokenLanguages))(_.codigoIso) { (primeraAparicion, siguiente) =>
      if primeraAparicion.nombre.trim.isEmpty then siguiente else primeraAparicion
    }
    val soloOriginales = soloComoOriginal(peliculas, hablados).map(codigo => Idioma(codigo, ""))
    (hablados ++ soloOriginales).sortBy(_.codigoIso)

  private def soloComoOriginal(peliculas: List[Pelicula], hablados: List[Idioma]): List[String] =
    val codigos = hablados.map(_.codigoIso).toSet
    peliculas.flatMap(_.originalLanguage).distinct.filterNot(codigos.contains).sorted

  // Tablas intermedias N:M: (pelicula_id, otra clave); distinct por si una lista repitiera un elemento
  private def pares(peliculas: List[Pelicula])(claves: Pelicula => List[String]): List[List[String]] =
    peliculas.flatMap(pelicula => claves(pelicula).distinct.map(clave => List(pelicula.id.toString, clave)))

  private def filaPelicula(pelicula: Pelicula): List[String] =
    List(
      pelicula.id.toString,
      texto(pelicula.imdbId),
      pelicula.title,
      pelicula.originalTitle,
      texto(pelicula.originalLanguage),
      texto(pelicula.overview),
      texto(pelicula.tagline),
      texto(pelicula.homepage),
      texto(pelicula.posterPath),
      texto(pelicula.releaseDate),
      texto(pelicula.runtime),
      texto(pelicula.budget),
      texto(pelicula.revenue),
      texto(pelicula.popularity.map(decimal)),
      texto(pelicula.voteAverage.map(decimal)),
      texto(pelicula.voteCount),
      texto(pelicula.status),
      booleano(pelicula.adult),
      booleano(pelicula.video),
      texto(pelicula.belongsToCollection.map(_.id))
    )

  // None -> celda vacía (NULL al cargar)
  private def texto[A](valor: Option[A]): String = valor.map(_.toString).getOrElse("")

  private def booleano(valor: Boolean): String = if valor then "1" else "0"

  // Sin notación científica: 0.000308 y no 3.08E-4 (así lo lee bien MySQL)
  private def decimal(numero: Double): String = java.math.BigDecimal.valueOf(numero).toPlainString

  // Lo que conviene saber de la exportación (va al final del resumen y en la documentación)
  private def notas(peliculas: List[Pelicula], pasada: Pasada): List[String] =
    val conDatosDistintos = personas(peliculas).groupBy(_.id).collect {
      case (id, apariciones)
          if apariciones.map(persona => (persona.nombre, persona.genero)).distinct.size > 1 ||
            apariciones.flatMap(_.fotoPerfil).distinct.size > 1 =>
        id
    }.toList.sorted
    val sinNombre = idiomas(peliculas).filter(_.nombre.trim.isEmpty).map(_.codigoIso)
    val hablados = catalogo(peliculas.flatMap(_.spokenLanguages))(_.codigoIso)(primera)
    List(
      s"persona: ${conDatosDistintos.size} ids traen datos distintos según la película " +
        s"(${conDatosDistintos.mkString(", ")}); se usó la primera aparición",
      s"idioma: ${sinNombre.size} códigos sin nombre en el dataset (name = NULL): ${sinNombre.mkString(", ")}",
      s"idioma: códigos que solo aparecen en original_language: ${soloComoOriginal(peliculas, hablados).mkString(", ")}",
      s"pelicula: ${peliculas.count(_.originalLanguage.isEmpty)} sin original_language (NULL)",
      s"calificacion: ${pasada.escritas.size} películas con ratings, ${pasada.usuarios.size} usuarios distintos, " +
        s"${pasada.repetidas} calificaciones repetidas (mismo usuario y película)",
      s"calificacion: ratings que no se pudo leer: " + (if pasada.sinLeer.isEmpty then "ninguno" else pasada.sinLeer.reverse.mkString("; "))
    )

  // ---------- Escribir los archivos ----------

  private def crearCarpeta(carpeta: File): Either[String, File] =
    if carpeta.isDirectory || carpeta.mkdirs() then Right(carpeta)
    else Left(s"No se pudo crear la carpeta '${carpeta.getPath}'")

  private def escribirTabla(carpeta: File, tabla: Tabla): Either[String, TablaExportada] =
    val archivo = File(carpeta, s"${tabla.nombre}.csv")
    Try(Using.resource(archivo.asCsvWriter[List[String]](rfc.withHeader(tabla.columnas*))) { escritor =>
      tabla.filas.foreach(fila => escritor.write(fila))
    }).toEither.left
      .map(error => s"No se pudo escribir '${archivo.getPath}': ${error.getMessage}")
      .map(_ => TablaExportada(tabla.nombre, archivo.getName, tabla.filas.size))

  // Lo que se va juntando en la segunda pasada por el dataset
  private final case class Pasada(escritas: Set[Int], usuarios: Set[Int], filas: Int, repetidas: Int, sinLeer: List[String])

  // ratings tiene 5,1 millones de calificaciones: se escriben mientras se leen, sin guardarlas en memoria.
  // Se toma la primera aparición de cada película que quedó después de la limpieza (igual que los duplicados).
  private def exportarCalificaciones(rutaDataset: String, idsLimpios: Set[Int], archivo: File): Either[String, Pasada] =
    Try(Using.resource(archivo.asCsvWriter[List[String]](rfc.withHeader(columnasCalificacion*))) { escritor =>
      LectorCsv.recorrerFilas(rutaDataset, Pasada(Set.empty, Set.empty, 0, 0, Nil)) { (pasada, celda) =>
        Validaciones.validarId(celda("id")).toOption.filter(id => idsLimpios.contains(id) && !pasada.escritas.contains(id)) match
          case None => pasada // película descartada o copia repetida
          case Some(id) =>
            LimpiezaJson.validarCalificaciones(celda("ratings")) match
              case Left(error) => pasada.copy(escritas = pasada.escritas + id, sinLeer = s"id $id: $error" :: pasada.sinLeer)
              case Right(calificaciones) =>
                // Un usuario califica una película una sola vez (la clave es pelicula_id + user_id).
                // Ordenadas por usuario: así MySQL inserta en el orden de la clave y la carga es más rápida
                val unicas = calificaciones.distinctBy(_.userId).sortBy(_.userId)
                unicas.foreach { calificacion =>
                  escritor.write(List(id.toString, calificacion.userId.toString, decimal(calificacion.rating), calificacion.timestamp.toString))
                }
                pasada.copy(
                  escritas = pasada.escritas + id,
                  usuarios = pasada.usuarios ++ unicas.map(_.userId),
                  filas = pasada.filas + unicas.size,
                  repetidas = pasada.repetidas + calificaciones.size - unicas.size
                )
      }
    }).toEither.left
      .map(error => s"No se pudo escribir '${archivo.getPath}': ${error.getMessage}")
      .flatten
