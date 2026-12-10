<!--
  Licensed to the Apache Software Foundation (ASF) under one or more
  license agreements; and to You under the Apache License, version 2.0:

    https://www.apache.org/licenses/LICENSE-2.0

  This file is part of the Apache Pekko project, which was derived from Akka.
-->

# Migration

* Before migrating to Apache Pekko Persistence Cassandra, ensure that you have [migrated](https://doc.akka.io/docs/akka-persistence-cassandra/1.0.6/migrations.html) to akka-persistence-cassandra 1.0.6
* The core [Pekko migration guide](https://pekko.apache.org/docs/pekko/1.0/project/migration-guides.html) is also worth reading.
* Note that this project uses the `pekko` [keyspace](https://cassandra.apache.org/_/glossary.html#keyspace) instead of `akka`.

## Keyspaces
As noted above the default keyspace has been changed. 
You can either:

* Adapt your configuration to use your current keyspace

```
  pekko.persistence.cassandra.journal.keyspace = "akka"
  pekko.persistence.cassandra.snapshot.keyspace = "akka_snapshot"
```

* Create new keyspaces for "pekko" and "pekko_snapshot" and restore your data into the new keyspace

## Configuration

All classes, plugin keys and profiles have also been adapted. 
Please refer to [reference.conf](https://github.com/apache/pekko-persistence-cassandra/blob/main/core/src/main/resources/reference.conf) on how to adapt your configuration.

## Migrating from 1.x to 2.0

Apache Pekko Persistence Cassandra 2.0 is built with Pekko 2.0 and is not binary compatible with the 1.x releases.
See the @ref:[release notes](release-notes/releases-2.0.md) for the full list of changes.

The Cassandra schema is unchanged, so there is no data migration. The tables written by the 1.x releases are read as they are.

### Before you upgrade

* Upgrade to the latest Pekko Persistence Cassandra 1.1.x release and the latest Pekko 1.x release first, and fix the deprecation warnings in your own code.
* Read the [Pekko 2.0 migration guide](https://pekko.apache.org/docs/pekko/current/project/migration-guides.html). Most of the work in this upgrade is the Pekko upgrade itself.

### Requirements

* Java 17 or later.
* Scala 2.13 or Scala 3.3. Scala 2.12 is no longer supported.
* Pekko 2.0.x and Pekko Connectors 2.0.x. Every Pekko library on the classpath must be a 2.x version, including Pekko HTTP, Pekko Management and Pekko Projection if you use them.

### Rolling upgrades

This plugin adds no rolling upgrade steps of its own: the schema and the stored event and snapshot formats are the same as in 1.x. Whether your cluster can be upgraded node by node depends on Pekko itself, so follow the Pekko 2.0 migration guide for that.

### Keyspace and table names

The configured keyspace and table names are now validated when the plugin starts. An unquoted name must start with a letter and may have up to 48 alphanumeric characters and underscores. A double-quoted name of 1 to 48 characters is also accepted.

A name that Cassandra would have rejected used to fail later, when the first statement was run. It now fails at startup with an `IllegalArgumentException`.

### CassandraLauncher has been removed

The `pekko-persistence-cassandra-launcher` artifact is no longer published and there is no 2.0 version of it. If your tests start an embedded Cassandra with `CassandraLauncher`, remove the dependency and start Cassandra another way, for example with [Testcontainers](https://testcontainers.com/modules/cassandra/). See @ref:[Testing](testing.md) for the options.

### Closing the reconciliation and cleanup tools

`Reconciliation`, `Cleanup` and `EventsByTagMigration` each start an actor that used to live for as long as the `ActorSystem`. They now have a `close` method. Existing code keeps working, but call `close` once the operations have completed if you create these tools more than once.

Java users can switch to `org.apache.pekko.persistence.cassandra.cleanup.javadsl.Cleanup` and `org.apache.pekko.persistence.cassandra.reconciler.javadsl.Reconciliation`.

### Optional: Unified Compaction Strategy

If you run Cassandra 5.0 or later, you can use the `UnifiedCompactionStrategy`. The plugin only applies the configured compaction strategy to tables that it creates. See @ref:[the journal documentation](journal.md#unified-compaction-strategy-cassandra-5-0-) for how to alter existing tables.
