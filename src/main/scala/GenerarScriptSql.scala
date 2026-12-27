import exportacion.GeneradorSql
import views.ConsolaView

// PFR-05: genera el script SQL que carga los datos depurados, a partir de los CSV de data/salida/
//   sbt "runMain ExportarCsv"        (primero: escribe los CSV limpios)
//   sbt "runMain GenerarScriptSql"   (escribe data/salida/carga_peliculas.sql)
object GenerarScriptSql:

  private val carpetaPorDefecto = "data/salida"

  def main(args: Array[String]): Unit =
    ejecutar(args.headOption.getOrElse(carpetaPorDefecto))

  def ejecutar(carpeta: String = carpetaPorDefecto): Boolean =
    val archivo = s"$carpeta/carga_peliculas.sql"
    ConsolaView.mostrarResultado(GeneradorSql.generar(carpeta, archivo)) { tablas =>
      ConsolaView.mostrarScriptSql(archivo, GeneradorSql.filasPorInsert, tablas)
    }
