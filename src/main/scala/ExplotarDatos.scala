import basedatos.{Conexion, ConsultasPeliculas}
import cats.effect.unsafe.implicits.global
import cats.syntax.all.*
import java.time.Instant
import models.CalificacionUsuario
import views.ConsolaView

// PFR-06: consultas a la base peliculas_db desde Scala (doobie + pool HikariCP).
// Antes la base debe estar creada y cargada (ver sql/README.md).
//   sbt "runMain ExplotarDatos"
object ExplotarDatos:

  // Usuario que no existe en el dataset (los ids llegan a 270896): sirve para probar INSERT, UPDATE y DELETE
  private val usuarioDePrueba = 999999

  def main(args: Array[String]): Unit =
    ejecutar()

  def ejecutar(): Boolean =
    val resultado = Conexion.leerDatos().flatMap { datos =>
      val nueva = CalificacionUsuario(155, usuarioDePrueba, BigDecimal("4.0"), Instant.now.getEpochSecond)
      val consultas = Conexion.pool(datos).use { xa =>
        def ejecutar[A](consulta: doobie.ConnectionIO[A]) = ConsultasPeliculas.ejecutar(xa, consulta)
        // mapN con IO va en orden: una consulta empieza cuando termina la anterior
        (
          ejecutar(ConsultasPeliculas.mejorValoradas(1000, 10)),
          ejecutar(ConsultasPeliculas.reparto("The Dark Knight", 8)),
          ejecutar(ConsultasPeliculas.calificacionesPorAnio),
          ejecutar(ConsultasPeliculas.sagasConMasPeliculas(5)),
          ejecutar(ConsultasPeliculas.ejemploDml(nueva, BigDecimal("4.5")))
        ).mapN(ConsolaView.formatearExplotacion)
      }
      consultas.attempt.unsafeRunSync().left.map(error => s"No se pudo conectar con MySQL: ${error.getMessage}")
    }
    ConsolaView.mostrarResultado(resultado)(ConsolaView.mostrarLineas)
