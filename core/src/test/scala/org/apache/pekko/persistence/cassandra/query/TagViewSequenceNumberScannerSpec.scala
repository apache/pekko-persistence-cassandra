/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * license agreements; and to You under the Apache License, version 2.0:
 *
 *   https://www.apache.org/licenses/LICENSE-2.0
 *
 * This file is part of the Apache Pekko project, which was derived from Akka.
 */

/*
 * Copyright (C) 2016-2020 Lightbend Inc. <https://www.lightbend.com>
 */

package org.apache.pekko.persistence.cassandra.query

import java.time.{ LocalDateTime, ZoneOffset }
import java.util.UUID
import java.util.concurrent.CompletionException

import scala.concurrent.duration.Duration

import com.datastax.oss.driver.api.core.servererrors.InvalidQueryException
import com.datastax.oss.driver.api.core.uuid.Uuids

import org.apache.pekko
import pekko.persistence.PersistentRepr
import pekko.persistence.cassandra.journal.CassandraJournal.{ PersistenceId, TagPidSequenceNr }
import pekko.persistence.cassandra.journal.CassandraJournalStatements
import pekko.persistence.cassandra.query.TagViewSequenceNumberScannerSpec.config
import pekko.persistence.cassandra.{ CassandraLifecycle, CassandraSpec, Hour, PluginSettings }
import pekko.persistence.query.NoOffset
import pekko.serialization.{ Serialization, SerializationExtension }
import pekko.stream.scaladsl.Sink

import org.scalatest.BeforeAndAfter
import org.scalatest.time.{ Seconds, Span }

import com.typesafe.config.ConfigFactory

object TagViewSequenceNumberScannerSpec {
  val bucketSize = Hour
  val name = "EventsByTagSequenceNumberScanningSpec"
  val config = ConfigFactory.parseString(s"""
      |pekko.persistence.cassandra.events-by-tag.bucket-size = ${bucketSize.toString}
    """.stripMargin).withFallback(CassandraLifecycle.config)
}

class TagViewSequenceNumberScannerSpec extends CassandraSpec(config) with TestTagWriter with BeforeAndAfter {

  import TagViewSequenceNumberScannerSpec._

  implicit override val patienceConfig: PatienceConfig =
    PatienceConfig(timeout = Span(5, Seconds), interval = Span(1, Seconds))

  override val settings = PluginSettings(system)
  val serialization: Serialization = SerializationExtension(system)

  before {
    clearAllEvents()
  }

  "Tag Pid Sequence Number Scanning" must {

    "be empty for no events" in {
      val now = Uuids.timeBased()
      val pidSequenceNrs = queries.calculateStartingTagPidSequenceNrs("Tag1", now).futureValue
      pidSequenceNrs should equal(Map.empty[PersistenceId, (TagPidSequenceNr, UUID)])
    }

    "pick the lowest sequence number after the offset and deduct 1" in {
      // not picked up as before the offset
      writeTaggedEvent(PersistentRepr("p2e4", persistenceId = "p2"), Set("blue"), 4, bucketSize)
      val now = Uuids.timeBased()
      writeTaggedEvent(PersistentRepr("p1e1", persistenceId = "p1"), Set("blue"), 1, bucketSize)
      writeTaggedEvent(PersistentRepr("p1e2", persistenceId = "p1"), Set("blue"), 2, bucketSize)

      writeTaggedEvent(PersistentRepr("p2e1", persistenceId = "p2"), Set("blue"), 5, bucketSize)
      writeTaggedEvent(PersistentRepr("p2e2", persistenceId = "p2"), Set("blue"), 6, bucketSize)
      writeTaggedEvent(PersistentRepr("p2e3", persistenceId = "p2"), Set("blue"), 7, bucketSize)

      val pidSequenceNrs = queries.calculateStartingTagPidSequenceNrs("blue", now).futureValue.map {
        case (persistenceId, (tagSeqNr, _)) => (persistenceId, tagSeqNr)
      }
      pidSequenceNrs should equal(Map("p1" -> 0, "p2" -> 4))
    }

    "allow selecting of max pid sequence nrs" in {
      // not picked up as before the offset
      val before = Uuids.timeBased()
      writeTaggedEvent(PersistentRepr("p1e1", persistenceId = "p1"), Set("blue"), 1, bucketSize)
      writeTaggedEvent(PersistentRepr("p1e2", persistenceId = "p1"), Set("blue"), 2, bucketSize)

      writeTaggedEvent(PersistentRepr("p2e1", persistenceId = "p2"), Set("blue"), 5, bucketSize)
      writeTaggedEvent(PersistentRepr("p2e2", persistenceId = "p2"), Set("blue"), 6, bucketSize)
      val after = Uuids.timeBased()
      // not picked up as is after
      writeTaggedEvent(PersistentRepr("p2e3", persistenceId = "p2"), Set("blue"), 7, bucketSize)

      val pidSequenceNrs = queries.tagViewScanner.futureValue
        .scan("blue", before, after, bucketSize, Duration.Zero, math.max)
        .futureValue
        .map {
          case (persistenceId, (tagSeqNr, _)) => (persistenceId, tagSeqNr)
        }
      pidSequenceNrs should equal(Map("p1" -> 2, "p2" -> 6))
    }

    "be able to scan multiple buckets" in {
      val threeBucketsAgo = LocalDateTime.now(ZoneOffset.UTC).minusHours(3)
      writeTaggedEvent(threeBucketsAgo, PersistentRepr("p1e1", persistenceId = "p1"), Set("blue"), 1, bucketSize)
      writeTaggedEvent(threeBucketsAgo, PersistentRepr("p1e2", persistenceId = "p1"), Set("blue"), 2, bucketSize)

      val twoBucketsAgo = LocalDateTime.now(ZoneOffset.UTC).minusHours(2)
      writeTaggedEvent(twoBucketsAgo, PersistentRepr("p2e1", persistenceId = "p2"), Set("blue"), 1, bucketSize)

      writeTaggedEvent(twoBucketsAgo, PersistentRepr("p3e1", persistenceId = "p3"), Set("blue"), 5, bucketSize)
      writeTaggedEvent(twoBucketsAgo, PersistentRepr("p3e1", persistenceId = "p3"), Set("blue"), 6, bucketSize)
      val before = Uuids.startOf(threeBucketsAgo.toInstant(ZoneOffset.UTC).toEpochMilli)
      val after = Uuids.timeBased()
      val pidSequenceNrs = queries.tagViewScanner.futureValue
        .scan("blue", before, after, bucketSize, Duration.Zero, math.max)
        .futureValue
        .map {
          case (persistenceId, (tagSeqNr, _)) => (persistenceId, tagSeqNr)
        }
      pidSequenceNrs should equal(Map("p1" -> 2, "p2" -> 1, "p3" -> 6))
    }
  }
}

class TagViewScannerRecoverySpec
    extends CassandraSpec(ConfigFactory.parseString("pekko.persistence.cassandra.journal.tables-autocreate = off"),
      dumpRowsOnFailure = false)
    with TestTagWriter {
  override val settings: PluginSettings = PluginSettings(system)
  override val serialization: Serialization = SerializationExtension(system)

  // Start the read journal before its tag view exists; do not let a writer initialize the schema first.
  override def awaitPersistenceInit(): Unit = ()

  "Tag queries" must {
    "recover on the same read journal after the tag view becomes available" in {
      val statements = new CassandraJournalStatements(settings)
      cluster.execute(statements.createKeyspace)
      val journal = queries

      def driverCause(error: Throwable): Throwable = error match {
        case e: CompletionException => e.getCause
        case other                  => other
      }

      // Wait for the scanner preparation itself to fail, not just the main tag query statement.
      driverCause(journal.tagViewScanner.failed.futureValue) shouldBe a[InvalidQueryException]
      val firstQuery = journal.currentEventsByTag("blue", NoOffset).runWith(Sink.seq)
      driverCause(firstQuery.failed.futureValue) shouldBe a[InvalidQueryException]

      cluster.execute(statements.createTagsTable)
      writeTaggedEvent(PersistentRepr("first", persistenceId = "p1", sequenceNr = 1L), Set("blue"), 1L,
        eventsByTagSettings.bucketSize)
      journal.currentEventsByTag("blue", NoOffset).map(_.event).runWith(Sink.seq).futureValue shouldBe Seq("first")
      journal.eventsByTag("blue", NoOffset).map(_.event).runWith(Sink.head).futureValue shouldBe "first"
    }
  }
}
