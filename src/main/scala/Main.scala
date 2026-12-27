import controllers.LimpiezaController
import pruebas.{PruebasAnalisis, PruebasExportacion, PruebasLimpieza, PruebasReglas}
import scala.annotation.tailrec
import scala.util.{Failure, Success, Try}
import views.ConsolaView

// Punto de entrada del proyecto: un menú para ejecutar todo en orden o cada parte por separado.
// Se abre con el botón Run de IntelliJ sobre Main (o con sbt run). Otro dataset: sbt "run data/muestra.csv"
// Para MySQL hace falta src/main/resources/credenciales.conf (copia de credenciales.ejemplo.conf con la clave).
object Main:

  private val rutaPorDefecto = "data/pi_movies_complete.csv"
  private val carpetaSalida = "data/salida"

  // Opción del menú: la acción recibe la ruta del dataset y devuelve true si terminó bien.
  // aviso: pregunta que se hace antes de ejecutarla (crear la base borra la anterior)
  private final case class Opcion(numero: String, texto: String, accion: String => Boolean, aviso: Option[String] = None)

  private val avisoBase = "La base peliculas_db se borra y se crea vacía. ¿Continuar?"

  // Pasos del proyecto, en orden: cada uno usa lo que deja el anterior
  private val pasos = List(
    Opcion("2", "Leer y limpiar el dataset (PFR-03)", limpiar),
    Opcion("3", "Análisis descriptivo, crudo frente a depurado (PFR-04)", ruta => AnalizarDatos.ejecutar(ruta)),
    Opcion("4", "Exportar los datos limpios a CSV, uno por tabla", ruta => ExportarCsv.ejecutar(ruta, carpetaSalida)),
    Opcion("5", "Generar el script SQL de carga (PFR-05)", _ => GenerarScriptSql.ejecutar(carpetaSalida)),
    Opcion("6", "Crear la base peliculas_db en MySQL (BD-09)", _ => CrearBaseDatos.ejecutar(), Some(avisoBase)),
    Opcion("7", "Cargar los CSV en MySQL con el pool de conexiones (BD-10)", _ => CargarBaseDatos.ejecutar(carpetaSalida)),
    Opcion("8", "Consultas desde Scala (PFR-06)", _ => ExplotarDatos.ejecutar()),
    Opcion("9", "Prueba de concepto en MongoDB (BD-11)", _ => PruebaNoSql.ejecutar())
  )

  private val opciones =
    Opcion("1", "Ejecutar todo en orden (pasos 2 a 9, unos 5 minutos)", todo, Some(s"Se ejecutan los pasos 2 a 9. $avisoBase")) ::
      (pasos :+ Opcion("10", "Pruebas del programa", _ => pruebas()))

  def main(args: Array[String]): Unit =
    menu(args.headOption.getOrElse(rutaPorDefecto))

  @tailrec
  private def menu(ruta: String): Unit =
    ConsolaView.mostrarMenu(ruta, opciones.map(opcion => (opcion.numero, opcion.texto)))
    ConsolaView.leerOpcion() match
      case None | Some("0") => ConsolaView.mostrarAviso("Fin del programa")
      case Some(numero) =>
        opciones.find(_.numero == numero) match
          case Some(opcion) if opcion.aviso.forall(ConsolaView.confirmar) => correr(opcion, ruta)
          case Some(_)                                                    => ConsolaView.mostrarAviso("No se ejecutó")
          case None                                                       => ConsolaView.mostrarError(s"No existe la opción $numero")
        menu(ruta)

  // Muestra el título del paso y lo ejecuta; un error inesperado se muestra sin cerrar el menú
  private def correr(opcion: Opcion, ruta: String): Boolean =
    ConsolaView.mostrarPaso(opcion.numero, opcion.texto)
    Try(opcion.accion(ruta)) match
      case Success(bien) => bien
      case Failure(error) =>
        ConsolaView.mostrarError(s"El paso ${opcion.numero} falló: ${error.getMessage}")
        false

  // Pasos 2 a 9 en orden. Si uno falla se detiene, porque los siguientes necesitan lo que ese debía dejar
  private def todo(ruta: String): Boolean =
    val hechos = enOrden(pasos, ruta, Nil)
    val estados = pasos.map(paso => (paso.numero, paso.texto, hechos.collectFirst { case (hecho, bien) if hecho == paso => bien }))
    ConsolaView.mostrarResumenPasos(estados)
    hechos.size == pasos.size && hechos.forall((_, bien) => bien)

  @tailrec
  private def enOrden(pendientes: List[Opcion], ruta: String, hechos: List[(Opcion, Boolean)]): List[(Opcion, Boolean)] =
    pendientes match
      case Nil => hechos.reverse
      case paso :: resto =>
        if correr(paso, ruta) then enOrden(resto, ruta, (paso, true) :: hechos)
        else ((paso, false) :: hechos).reverse

  private def limpiar(ruta: String): Boolean =
    ConsolaView.mostrarResultado(LimpiezaController.procesarArchivo(ruta))(ConsolaView.mostrarLimpieza)

  // Las pruebas terminan con assert: si una falla lanza un error, que aquí se muestra sin cerrar el menú
  private def pruebas(): Boolean =
    List[Array[String] => Unit](PruebasReglas.main, PruebasLimpieza.main, PruebasExportacion.main, PruebasAnalisis.main)
      .map(prueba => Try(prueba(Array.empty)))
      .map {
        case Success(_) => true
        case Failure(error) =>
          ConsolaView.mostrarError(error.getMessage)
          false
      }
      .forall(identity)
