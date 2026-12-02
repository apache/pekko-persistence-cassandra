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

package org.apache.pekko.persistence.cassandra.snapshot

import org.apache.pekko
import pekko.actor.ActorSystem
import pekko.annotation.InternalApi
import pekko.persistence.cassandra.PluginSettings.getReplicationStrategy
import pekko.persistence.cassandra.PluginSettings.validateKeyspaceName
import pekko.persistence.cassandra.PluginSettings.validateTableName
import pekko.persistence.cassandra.compaction.CassandraCompactionStrategy
import pekko.persistence.cassandra.getListFromConfig

import com.typesafe.config.Config

/** INTERNAL API */
@InternalApi private[pekko] class SnapshotSettings private[cassandra] (config: Config) {
  // Retain the original constructor for callers compiled against it.
  def this(system: ActorSystem, config: Config) = this(config)

  private val snapshotConfig = config.getConfig("snapshot")

  val writeProfile: String = snapshotConfig.getString("write-profile")
  val readProfile: String = snapshotConfig.getString("read-profile")

  val keyspaceAutoCreate: Boolean = snapshotConfig.getBoolean("keyspace-autocreate")
  val tablesAutoCreate: Boolean = snapshotConfig.getBoolean("tables-autocreate")

  val keyspace: String = validateKeyspaceName(snapshotConfig.getString("keyspace"))

  val table: String = validateTableName(snapshotConfig.getString("table"))

  val tableCompactionStrategy: CassandraCompactionStrategy =
    CassandraCompactionStrategy(snapshotConfig.getConfig("table-compaction-strategy"))

  val replicationStrategy: String = getReplicationStrategy(
    snapshotConfig.getString("replication-strategy"),
    snapshotConfig.getInt("replication-factor"),
    getListFromConfig(snapshotConfig, "data-center-replication-factors"))

  val gcGraceSeconds: Long = snapshotConfig.getLong("gc-grace-seconds")

  val maxLoadAttempts: Int = snapshotConfig.getInt("max-load-attempts")

}
