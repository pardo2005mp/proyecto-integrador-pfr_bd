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
    // Fuentes en UTF-8 (títulos e idiomas con tildes, cirílico, chino...) y avisos útiles del compilador.
    scalacOptions ++= Seq("-encoding", "UTF-8", "-deprecation", "-feature", "-unchecked"),
    // Hay varios puntos de entrada (Main y los de pruebas/); `sbt run` ejecuta Main.
    Compile / run / mainClass := Some("Main")
  )
