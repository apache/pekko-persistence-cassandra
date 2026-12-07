<!--
  Licensed to the Apache Software Foundation (ASF) under one or more
  contributor license agreements. See the NOTICE file distributed with
  this work for additional information regarding copyright ownership.
  The ASF licenses this file to You under the Apache License, Version 2.0
  (the "License"); you may not use this file except in compliance with
  the License. You may obtain a copy of the License at

     http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

# Release Notes (2.0.x)

@@@ warning

Apache Pekko Persistence Cassandra 2.0.x is not binary compatible with Pekko 1.x. It requires Pekko 2.0.x and
Pekko Connectors 2.0.x, and all the Pekko libraries on your classpath need to be 2.x versions.
See the @ref:[migration guide](../migrations.md#migrating-from-1-x-to-2-0) and the
[Pekko 2.0 release notes](https://pekko.apache.org/docs/pekko/current/release-notes/releases-2.0.html).

@@@

## 2.0.0

Release notes for Apache Pekko Persistence Cassandra 2.0.0. See [GitHub Milestone](https://github.com/apache/pekko-persistence-cassandra/milestone/3?closed=1) for a fuller list of changes.

The Cassandra schema is unchanged. Journals and snapshot stores written by the 1.x releases can be read by 2.0.0 without a data migration.

### Main changes

* Built with Pekko 2.0.0 and Pekko Connectors 2.0.0 ([PR407](https://github.com/apache/pekko-persistence-cassandra/pull/407))
* Java 17 is the minimum supported Java version ([PR406](https://github.com/apache/pekko-persistence-cassandra/pull/406))
* Scala 2.12 support has been dropped. Scala 2.13 and Scala 3.3 are supported ([PR314](https://github.com/apache/pekko-persistence-cassandra/pull/314))
* Keyspace and table names are validated when the plugin settings are loaded, so an invalid name now fails at startup ([PR476](https://github.com/apache/pekko-persistence-cassandra/pull/476))
* The `pekko-persistence-cassandra-launcher` module and its `CassandraLauncher` class have been removed. The project's own tests now use [Testcontainers](https://testcontainers.com/modules/cassandra/) ([PR404](https://github.com/apache/pekko-persistence-cassandra/pull/404))

### Additions

* Support the Cassandra 5.0 `UnifiedCompactionStrategy` for tables that the plugin creates. See @ref:[Unified Compaction Strategy](../journal.md#unified-compaction-strategy-cassandra-5-0-) ([#364](https://github.com/apache/pekko-persistence-cassandra/issues/364), [PR532](https://github.com/apache/pekko-persistence-cassandra/pull/532))
* Add the `events-by-tag.max-buffer-size` setting to put an upper bound on the number of events that a tag writer buffers. The default is `unlimited`, which is the behaviour of earlier versions ([PR478](https://github.com/apache/pekko-persistence-cassandra/pull/478))
* Add `Reconciliation.close`, `Cleanup.close` and `EventsByTagMigration.close` to stop the tag writers actor that these tools start ([PR492](https://github.com/apache/pekko-persistence-cassandra/pull/492), [PR493](https://github.com/apache/pekko-persistence-cassandra/pull/493), [PR494](https://github.com/apache/pekko-persistence-cassandra/pull/494))

### Java DSL improvements

* Add `cleanup.javadsl.Cleanup` and `reconciler.javadsl.Reconciliation`, which use `CompletionStage`, `Optional` and Java collections ([PR543](https://github.com/apache/pekko-persistence-cassandra/pull/543))
* Add `CleanupSettings.getOperationTimeout`, which returns a `java.time.Duration` ([PR543](https://github.com/apache/pekko-persistence-cassandra/pull/543))

### Bug Fixes

* Replay and `eventsByPersistenceId` queries stopped early when a single write larger than `target-partition-size` left a whole partition empty ([PR533](https://github.com/apache/pekko-persistence-cassandra/pull/533))
* A persisted `SerializedEvent` was stored with the serializer id and manifest of the wrapper instead of those of the wrapped event ([PR529](https://github.com/apache/pekko-persistence-cassandra/pull/529))
* `Reconciliation` did not recover after one of its prepared statements failed to prepare ([PR516](https://github.com/apache/pekko-persistence-cassandra/pull/516))
* The tag writer `Buffer` could break its own invariant after `addPending`, and miscounted its size ([PR514](https://github.com/apache/pekko-persistence-cassandra/pull/514), [PR478](https://github.com/apache/pekko-persistence-cassandra/pull/478))
* `eventsByTag` and `currentEventsByTag` queries on a read journal kept failing after the tag view statements had failed to prepare once, for example because the table did not exist yet. A new query now prepares them again ([PR567](https://github.com/apache/pekko-persistence-cassandra/pull/567))
* Concurrent callers could each start their own preparation of the same statement, and a failed attempt could discard the statement that another caller had prepared successfully. Callers now share one attempt ([PR561](https://github.com/apache/pekko-persistence-cassandra/pull/561))

### Performance

* Keep the snapshot store's prepared statements for reuse ([PR546](https://github.com/apache/pekko-persistence-cassandra/pull/546))
* Recovery no longer reads back through the tombstones of deleted events when it looks for the highest sequence number. The query is now bounded by the snapshot or `deleted_to` sequence number ([#240](https://github.com/apache/pekko-persistence-cassandra/issues/240), [PR488](https://github.com/apache/pekko-persistence-cassandra/pull/488))

### Documentation

* Configure Astra DB with an application token ([PR545](https://github.com/apache/pekko-persistence-cassandra/pull/545))
* Amazon Keyspaces: set `LOCAL_QUORUM` on the journal and snapshot profiles and show the truststore configuration ([PR515](https://github.com/apache/pekko-persistence-cassandra/pull/515), [PR559](https://github.com/apache/pekko-persistence-cassandra/pull/559))
* Link to the Apache Cassandra Java Driver 4.19 documentation instead of the DataStax 4.17 manual ([PR566](https://github.com/apache/pekko-persistence-cassandra/pull/566))
* Document the Cassandra driver page size ([PR489](https://github.com/apache/pekko-persistence-cassandra/pull/489))
* Elaborate on event deletion and retention ([PR396](https://github.com/apache/pekko-persistence-cassandra/pull/396))

### Dependency Changes

* Pekko 2.0.0
* Pekko Connectors 2.0.0
* Apache Cassandra Java Driver 4.19.4
* Netty 4.2.21.Final
