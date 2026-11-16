scalaVersion := "3.8.4"

assembly / mainClass := Some("http.Main")
assembly / assemblyJarName := "universitychallenge.jar"

lazy val root = (project in file("."))
  .settings(
    name := "UniversityChallenge",
    libraryDependencies ++= Seq(
      "org.postgresql" % "postgresql" % "42.7.14",
      "org.apache.pekko" %% "pekko-actor-typed" % "2.0.0",
      "org.apache.pekko" %% "pekko-stream" % "2.0.0",
      "org.apache.pekko" %% "pekko-http" % "2.0.0"
    )
  )
