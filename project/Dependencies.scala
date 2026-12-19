/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * license agreements; and to You under the Apache License, version 2.0:
 *
 *   https://www.apache.org/licenses/LICENSE-2.0
 *
 * This file is part of the Apache Pekko project, which was derived from pekko.
 */

import sbt._

object Dependencies {
  // keep in sync with .github/workflows/unit-tests.yml
  val scala213Version = "2.13.18"
  val scala3Version = "3.3.9"
  val scala3NextVersion = "3.9.0"
  val publishedScalaVersions = Seq(scala213Version, scala3Version)

  val pekkoVersion = PekkoCoreDependency.version
  val pekkoVersionInDocs = PekkoCoreDependency.default.link
  val cassandraVersionInDocs = "4.0"

  // Should be sync with the version of the driver in Pekko Connectors Cassandra
  val driverVersion = "4.19.4"
  // The Apache driver publishes the 4.19.x manual and API docs under 4.19.0.
  val driverDocsUrl = "https://apache.github.io/cassandra-java-driver/4.19.0"

  val pekkoConnectorsVersion = PekkoConnectorsDependency.version
  val pekkoConnectorsVersionInDocs = PekkoConnectorsDependency.default.link

  val logbackVersion = "1.6.10"

  val nettyVersion = "4.2.22.Final"
  val logback = "ch.qos.logback" % "logback-classic" % logbackVersion

  val testcontainersVersion = "2.0.5"

  val pekkoPersistenceCassandraDependencies = Seq(
    "org.apache.cassandra" % "java-driver-core" % driverVersion,
    "io.netty" % "netty-handler" % nettyVersion,
    logback % Test,
    "org.scalatest" %% "scalatest" % "3.2.20" % Test,
    "org.testcontainers" % "testcontainers-cassandra" % testcontainersVersion % Test)

  val exampleDependencies = Seq(
    logback,
    "org.hdrhistogram" % "HdrHistogram" % "2.1.12")

  val dseTestDependencies = Seq(
    "com.datastax.dse" % "dse-java-driver-core" % "2.3.0" % Test,
    logback % Test)
}
