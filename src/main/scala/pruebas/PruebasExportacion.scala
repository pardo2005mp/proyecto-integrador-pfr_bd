package pruebas

import controllers.LimpiezaController
import exportacion.{ExportadorCsv, GeneradorSql}
import java.io.File
import java.nio.file.Files
import kantan.csv.*
import kantan.csv.ops.*
import lectura.{ConversorPelicula, LectorCsv}
import models.{Calificacion, Coleccion, Genero, Pelicula}
import scala.io.Codec
import utils.LimpiezaJson
import utils.LimpiezaJson.given

// Pruebas del proyecto completo: columnas JSON nuevas, recuperación de listas cortadas
// y filas que van a los CSV. Usan filas reales (Ocean's Eleven y data/muestra.csv) y casos construidos.
// Se corre con: sbt "runMain pruebas.PruebasExportacion"
object PruebasExportacion:

  import PruebasReglas.{cumple, igual, mostrar}

  private given Codec = Codec.UTF8

  def main(args: Array[String]): Unit =
    val casos = casosJson ++ casosTablas ++ casosArchivos
    casos.foreach(mostrar)
    val fallidos = casos.filterNot(_.aprobado)
    println(s"\n${casos.size} comprobaciones: ${casos.size - fallidos.size} correctas, ${fallidos.size} fallidas")
    assert(fallidos.isEmpty, s"Fallaron: ${fallidos.map(caso => s"${caso.funcion}(${caso.entrada})").mkString("; ")}")

  private val ocean: Option[Pelicula] = ConversorPelicula.convertir(PruebasLimpieza.oceansEleven).toOption.map(_.pelicula)

  private lazy val muestra = LectorCsv.leerArchivo("data/muestra.csv").toOption.toList.flatMap(_.filas)

  private def convertirMuestra(id: String) =
    muestra.find(_.id.trim == id).map(ConversorPelicula.convertir).flatMap(_.toOption)

  // ---------- Columnas JSON ----------

  def casosJson: List[CasoPrueba] =
    val darkKnight = convertirMuestra("155")
    List(
      igual(
        "recuperarLista",
        "\"[{'id': 16, 'name': 'Animation'}, {'id': 35, 'na\" [construida]: se queda el elemento completo",
        LimpiezaJson.recuperarLista[Genero]("[{'id': 16, 'name': 'Animation'}, {'id': 35, 'na"),
        List(Genero(16, "Animation"))
      ),
      igual(
        "recuperarLista",
        "\"[{'id': 16, 'na\" [construida]: ningún elemento completo",
        LimpiezaJson.recuperarLista[Genero]("[{'id': 16, 'na"),
        Nil
      ),
      igual(
        "convertir",
        "Battlestar Galactica: The Plan [id 105077] belongs_to_collection cortado en backdrop_path",
        convertirMuestra("105077").map(_.pelicula.belongsToCollection),
        Some(Some(Coleccion(91697, "Battlestar Galactica (Reboot) Collection", Some("/yB7QLUglaZSCFtC30emJEqfGuWi.jpg"), None)))
      ),
      igual(
        "convertir",
        "The Dark Knight [id 155] cast cortado a 13345 caracteres (elementos que quedan, último personaje, corrección)",
        darkKnight.map(limpia =>
          (limpia.pelicula.cast.size, limpia.pelicula.cast.lastOption.flatMap(_.personaje), limpia.correcciones.map(_.regla))
        ),
        Some((68, Some("Businessman"), List("validarReparto")))
      ),
      igual(
        "validarReparto",
        "cast de Ocean's Eleven (primeros 2) (nombre, personaje, orden)",
        LimpiezaJson.validarReparto(PruebasLimpieza.oceansEleven.cast).map(_.map(a => (a.persona.nombre, a.personaje, a.orden))),
        Right(List(("George Clooney", Some("Danny Ocean"), 0), ("Brad Pitt", Some("Rusty Ryan"), 1)))
      ),
      igual(
        "validarEquipo",
        "crew de Ocean's Eleven (primeros 2) (nombre, departamento, cargo, foto)",
        LimpiezaJson.validarEquipo(PruebasLimpieza.oceansEleven.crew).map(_.map(t => (t.persona.nombre, t.departamento, t.cargo, t.persona.fotoPerfil))),
        Right(List(("Debra Zane", "Production", "Casting", None), ("Terri Taylor", "Production", "Casting Associate", None)))
      ),
      igual(
        "validarReparto",
        "personaje vacío [construida]: queda None (NULL)",
        LimpiezaJson
          .validarReparto("[{'cast_id': 1, 'character': '', 'credit_id': 'a', 'gender': 0, 'id': 7, 'name': 'X', 'order': 0, 'profile_path': None}]")
          .map(_.map(_.personaje)),
        Right(List(None))
      ),
      igual(
        "validarCalificaciones",
        "objeto suelto en vez de lista (como en 489 películas) [construida]",
        LimpiezaJson.validarCalificaciones("""{"userId": 92908, "rating": 2.0, "timestamp": 900874462}"""),
        Right(List(Calificacion(92908, 2.0, 900874462L)))
      ),
      cumple("validarCalificaciones", "\"\" [construida]", LimpiezaJson.validarCalificaciones(""))(_.isLeft),
      igual(
        "validarPalabrasClave",
        "palabra clave 165803: 'telephone call' + espacio duro (\\xa0 en el dataset) -> se quita",
        LimpiezaJson.validarPalabrasClave("[{'id': 165803, 'name': 'telephone call\\xa0'}]").map(_.map(_.nombre)),
        Right(List("telephone call"))
      ),
      igual(
        "limpiarTexto",
        "título que termina en ZWJ (malayalam) [construida]: no se toca",
        LimpiezaJson.limpiarTexto(" abc\u200d "),
        "abc\u200d"
      )
    )

  // ---------- Filas de los CSV ----------

  def casosTablas: List[CasoPrueba] =
    val tablas = ocean.toList.flatMap(pelicula => ExportadorCsv.armarTablas(List(pelicula)))
    val filasDe = (nombre: String) => tablas.find(_.nombre == nombre).map(_.filas)
    // Dos películas construidas a partir de Ocean's Eleven: la misma persona con fotos distintas,
    // la segunda con idioma original 'ab' (no está en spoken_languages) y una popularidad muy chica
    val segunda = ocean.map { pelicula =>
      val primeraActuacion = pelicula.cast.head
      val otraFoto = primeraActuacion.copy(creditId = "otro", persona = primeraActuacion.persona.copy(fotoPerfil = Some("/otra.jpg")))
      pelicula.copy(id = 999, imdbId = None, originalLanguage = Some("ab"), popularity = Some(0.000308), cast = List(otraFoto), crew = Nil)
    }
    val dos = (ocean.toList ++ segunda.toList)
    val tablasDos = ExportadorCsv.armarTablas(dos)
    val filasDos = (nombre: String) => tablasDos.find(_.nombre == nombre).map(_.filas)
    List(
      igual(
        "armarTablas",
        "Ocean's Eleven: las 15 tablas que salen de las películas, en el orden de carga",
        tablas.map(_.nombre),
        ExportadorCsv.ordenDeCarga.filterNot(Set("usuario", "calificacion"))
      ),
      igual(
        "armarTablas",
        "fila de pelicula de Ocean's Eleven (id, imdb_id, title, release_date, budget, popularity, adult, coleccion_id)",
        filasDe("pelicula").flatMap(_.headOption).map(fila => List(0, 1, 2, 9, 11, 13, 17, 19).map(fila)),
        Some(List("161", "tt0240772", "Ocean's Eleven", "2001-12-07", "85000000", "12.114932", "0", "304"))
      ),
      igual(
        "armarTablas",
        "Ocean's Eleven: filas por tabla (compañías, palabras clave, actuaciones, trabajos, personas)",
        List("pelicula_compania", "pelicula_palabra_clave", "actuacion", "trabajo", "persona").map(nombre => filasDe(nombre).map(_.size)),
        List(Some(6), Some(3), Some(2), Some(2), Some(4))
      ),
      igual(
        "armarTablas",
        "misma persona con otra foto en otra película [construida]: se queda la primera aparición",
        filasDos("persona").map(_.filter(_.head == "1461")),
        Some(List(List("1461", "George Clooney", "2", "/esyiULfB7kSrhgzBkLamjsTTKEg.jpg")))
      ),
      igual(
        "armarTablas",
        "idioma 'ab' solo como original_language [construida]: va a idioma sin nombre (NULL)",
        filasDos("idioma").map(_.map(_.head)),
        Some(List("ab", "en", "it"))
      ),
      igual(
        "armarTablas",
        "popularity 0.000308 [construida]: sin notación científica y imdb_id NULL como celda vacía",
        filasDos("pelicula").flatMap(_.find(_.head == "999")).map(fila => (fila(13), fila(1))),
        Some(("0.000308", ""))
      )
    )

  // ---------- Exportar data/muestra.csv a una carpeta temporal y volver a leer los CSV ----------

  def casosArchivos: List[CasoPrueba] =
    val carpeta = Files.createTempDirectory("muestra-csv").toFile
    val peliculas = LimpiezaController.procesarArchivo("data/muestra.csv").toOption.toList.flatMap(_.peliculas.map(_.pelicula))
    val resumen = ExportadorCsv.exportar("data/muestra.csv", peliculas, carpeta.getPath)
    val leer = (tabla: String) => File(carpeta, s"$tabla.csv").asCsvReader[List[String]](rfc.withHeader).toList
    val peliculasLeidas = leer("pelicula")
    val calificaciones = leer("calificacion").collect { case Right(fila) => fila }
    List(
      igual(
        "exportar",
        "data/muestra.csv: 17 archivos, en el orden de carga",
        resumen.map(_.tablas.map(_.tabla)),
        Right(ExportadorCsv.ordenDeCarga)
      ),
      igual(
        "exportar",
        "data/muestra.csv: pelicula.csv leído otra vez con kantan es igual a lo que se escribió (comas, comillas, saltos de línea)",
        peliculasLeidas,
        ExportadorCsv.armarTablas(peliculas).find(_.nombre == "pelicula").toList.flatMap(_.filas).map(Right(_))
      ),
      igual(
        "exportar",
        "data/muestra.csv: filas de calificacion = las que dice el resumen, y usuario = usuarios distintos",
        resumen.map(r => r.tablas.filter(t => Set("calificacion", "usuario")(t.tabla)).map(_.filas)),
        Right(List(calificaciones.map(_(1)).distinct.size, calificaciones.size)) // columna 1 = user_id
      ),
      igual(
        "generar",
        "script SQL desde los CSV de data/muestra.csv: filas por tabla = filas de los CSV",
        GeneradorSql.generar(carpeta.getPath, File(carpeta, "carga.sql").getPath).map(_.map(t => (t.tabla, t.filas))),
        resumen.map(_.tablas.map(t => (t.tabla, t.filas)))
      ),
      cumple(
        "exportar",
        "data/muestra.csv: ratings de las 18 películas que quedan (ninguna sin leer)",
        resumen.map(_.notas.filter(_.startsWith("calificacion")))
      )(_.exists(notas => notas.exists(_.startsWith("calificacion: 18 películas con ratings")) && notas.exists(_.endsWith("ninguno"))))
    )
