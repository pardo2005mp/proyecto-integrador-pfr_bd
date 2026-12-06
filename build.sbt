ThisBuild / scalaVersion := "3.3.7"
ThisBuild / version := "0.1.0-SNAPSHOT"

lazy val root = (project in file("."))
  .settings(
    name := "practicum-movies",
    // Circe Parser: análisis y decodificación de las columnas JSON (genres, spoken_languages...).
    libraryDependencies += "io.circe" %% "circe-parser" % "0.14.6",
    // Fuentes en UTF-8 (títulos e idiomas con tildes, cirílico, chino...) y avisos útiles del compilador.
    scalacOptions ++= Seq("-encoding", "UTF-8", "-deprecation", "-feature", "-unchecked"),
    // Hay dos puntos de entrada (Main y pruebas.PruebasReglas); `sbt run` ejecuta Main.
    Compile / run / mainClass := Some("Main")
  )
