<!--
  Licensed to the Apache Software Foundation (ASF) under one or more
  license agreements; and to You under the Apache License, version 2.0:

    https://www.apache.org/licenses/LICENSE-2.0

  This file is part of the Apache Pekko project, which was derived from Akka.
-->

# Amazon Keyspaces

@@@ warning

**This project is not continuously tested against Keyspaces.**

@@@

[Amazon Keyspaces](https://docs.aws.amazon.com/keyspaces) is an Amazon service
that provides a Cassandra-like API, but it's not real Cassandra and has
different behaviour for some things (for example atomic persist of several
events is not possible).

## Configuration

Configure the authentication plugin in application.conf:

```
datastax-java-driver { 
  basic.contact-points = [ "cassandra.eu-central-1.amazonaws.com:9142"]
  basic.request.consistency = LOCAL_QUORUM
  basic.load-balancing-policy {
    class = DefaultLoadBalancingPolicy
    local-datacenter = eu-central-1
  }
  profiles {
    pekko-persistence-cassandra-profile {
      basic.request.consistency = LOCAL_QUORUM
    }
    pekko-persistence-cassandra-snapshot-profile {
      basic.request.consistency = LOCAL_QUORUM
    }
  }
  advanced {
    auth-provider = {
      class = software.aws.mcs.auth.SigV4AuthProvider
      aws-region = eu-central-1
    }
    ssl-engine-factory {
      class = DefaultSslEngineFactory
      truststore-path = "cassandra_truststore.jks"
      truststore-password = "my_password"
      hostname-validation = false
    }
  }
}
```

Note that the contact points must also be configured. You find the endpoints for different regions at https://docs.aws.amazon.com/keyspaces/latest/devguide/programmatic.endpoints.html

[Amazon Keyspaces requires `LOCAL_QUORUM` for writes](https://docs.aws.amazon.com/keyspaces/latest/devguide/consistency.html).
The journal and snapshot store use separate driver profiles. They default to `QUORUM` and `ONE`, respectively,
so setting `basic.request.consistency` alone does not change either profile. Set both profiles as shown above.

## Notes

Keyspace and table creation are asynchronous and not finished when the
returned Future is completed, so it is best to create the tables and keyspaces
manually before deploying your application.
