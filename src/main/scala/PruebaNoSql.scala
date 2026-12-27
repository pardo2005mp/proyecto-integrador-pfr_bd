import basedatos.Conexion
import cats.effect.IO
import cats.effect.unsafe.implicits.global
import nosql.PruebaMongo
import views.ConsolaView

// BD-11: prueba de concepto NoSQL. Lee las películas de MySQL y las guarda como documentos en MongoDB
// (base peliculas_nosql, colección peliculas); después hace dos consultas y una agregación.
// Opción 9 del menú de Main. Necesita la base cargada y MongoDB en el puerto 27017
object PruebaNoSql:

  def main(args: Array[String]): Unit =
    ejecutar()

  def ejecutar(): Boolean =
    val resultado = Conexion.leerDatos().flatMap { datos =>
      PruebaMongo.leerConfiguracion().flatMap { (uri, base) =>
        val prueba = Conexion.pool(datos).use(PruebaMongo.leerDocumentos).flatMap { documentos =>
          IO.blocking(PruebaMongo.ejecutar(uri, base, documentos))
        }
        prueba.attempt.unsafeRunSync()
          .left.map(error => s"No se pudo leer de MySQL: ${error.getMessage}")
          .flatten
          .map(nosql => (base, nosql))
      }
    }
    ConsolaView.mostrarResultado(resultado)((base, nosql) => ConsolaView.mostrarNoSql(base, nosql))
