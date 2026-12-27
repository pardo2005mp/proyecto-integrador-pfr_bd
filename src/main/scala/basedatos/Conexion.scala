package basedatos

import cats.effect.{IO, Resource}
import com.typesafe.config.ConfigFactory
import com.zaxxer.hikari.HikariConfig
import doobie.hikari.HikariTransactor
import scala.util.Try

// Proyecto completo: conexión a MySQL con un pool de HikariCP (doobie-hikari).
// Los datos salen de src/main/resources/application.conf; la clave va en credenciales.conf
// (no se sube a GitHub) o en la variable de entorno MYSQL_CLAVE.
object Conexion:

  final case class DatosConexion(url: String, usuario: String, clave: String, maximoConexiones: Int, filasPorLote: Int)

  // Either: si falta algo en la configuración se avisa en vez de lanzar la excepción
  def leerDatos(): Either[String, DatosConexion] =
    Try {
      val config = ConfigFactory.load().getConfig("basedatos")
      DatosConexion(
        url = config.getString("url"),
        usuario = config.getString("usuario"),
        clave = config.getString("clave"),
        maximoConexiones = config.getInt("maximo-conexiones"),
        filasPorLote = config.getInt("filas-por-lote")
      )
    }.toEither.left.map(error => s"Falta un dato de la conexión en application.conf: ${error.getMessage}")

  // Resource: el pool se abre al usarlo y se cierra solo al terminar, aunque haya un error
  def pool(datos: DatosConexion): Resource[IO, HikariTransactor[IO]] =
    HikariTransactor.fromHikariConfig[IO](configuracionHikari(datos))

  private def configuracionHikari(datos: DatosConexion): HikariConfig =
    val config = HikariConfig()
    config.setPoolName("pool-peliculas")
    config.setDriverClassName("com.mysql.cj.jdbc.Driver")
    config.setJdbcUrl(datos.url)
    config.setUsername(datos.usuario)
    config.setPassword(datos.clave)
    config.setMaximumPoolSize(datos.maximoConexiones)
    config
