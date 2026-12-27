ThisBuild / scalaVersion := "3.3.7"
ThisBuild / version := "0.1.0-SNAPSHOT"

lazy val root = (project in file("."))
  .settings(
    name := "practicum-movies",
    // Circe Parser: análisis y decodificación de las columnas JSON (genres, spoken_languages...).
    libraryDependencies += "io.circe" %% "circe-parser" % "0.14.6",
    // kantan.csv: lectura del CSV (avance 2). Solo existe para Scala 2.12 y 2.13,
    // así que desde Scala 3 se usa la versión de 2.13.
    libraryDependencies += ("com.nrinaudo" %% "kantan.csv" % "0.8.0").cross(CrossVersion.for3Use2_13),
    // Base de datos: doobie para el SQL desde Scala y HikariCP para el pool de conexiones a MySQL
    libraryDependencies ++= Seq(
      "org.tpolecat" %% "doobie-core" % "1.0.0-RC12",
      "org.tpolecat" %% "doobie-hikari" % "1.0.0-RC12",
      "com.mysql" % "mysql-connector-j" % "9.7.0",
      // Lee la configuración de la conexión (src/main/resources/application.conf)
      "com.typesafe" % "config" % "1.4.10",
      // HikariCP escribe sus mensajes con slf4j; sin esto avisa que no hay dónde escribirlos
      "org.slf4j" % "slf4j-simple" % "2.0.20",
      // Driver oficial de MongoDB para la prueba de concepto NoSQL (BD-11)
      "org.mongodb" % "mongodb-driver-sync" % "5.17.0"
    ),
    // Fuentes en UTF-8 (títulos e idiomas con tildes, cirílico, chino...) y avisos útiles del compilador.
    scalacOptions ++= Seq("-encoding", "UTF-8", "-deprecation", "-feature", "-unchecked"),
    // Hay varios objetos con main (Main y los de pruebas/). El programa principal es Main
    Compile / run / mainClass := Some("Main")
  )
