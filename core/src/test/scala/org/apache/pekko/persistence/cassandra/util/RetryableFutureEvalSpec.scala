/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apache.pekko.persistence.cassandra.util

import java.util.UUID
import java.util.concurrent.{ CountDownLatch, Executors, TimeUnit }
import java.util.concurrent.atomic.AtomicInteger

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration.DurationInt
import scala.concurrent.{ Await, ExecutionContext, Future, Promise }

import org.scalatest.concurrent.Eventually
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpecLike

class RetryableFutureEvalSpec extends AnyWordSpecLike with Matchers with Eventually {
  private val timeout = 5.seconds

  "RetryableFutureEval" should {
    "eval only once when there is just 1 thread" in {
      val lazyEval = RetryableFutureEval(() => Future.successful(UUID.randomUUID()))
      val uuid1 = Await.result(lazyEval.futureResult(), timeout)
      uuid1 should not be null
      Await.result(lazyEval.futureResult(), timeout) shouldEqual uuid1
    }
    "share an in-flight evaluation and cache the successful retry" in {
      val workers = ExecutionContext.fromExecutorService(Executors.newFixedThreadPool(2))
      val entered = new CountDownLatch(1)
      val release = new CountDownLatch(1)
      val calls = new AtomicInteger()
      val attempt = Promise[String]()
      val prepared = Future.successful("prepared")
      val failure = new IllegalStateException("preparation failed")
      val evaluator = RetryableFutureEval(() => {
        if (calls.incrementAndGet() == 1) {
          entered.countDown()
          assert(release.await(timeout.toMillis, TimeUnit.MILLISECONDS))
          attempt.future
        } else prepared
      })

      try {
        val first = Future(evaluator.futureResult()(ExecutionContext.parasitic))(workers)
        entered.await(timeout.toMillis, TimeUnit.MILLISECONDS) shouldBe true
        val joined = Await.result(Future(evaluator.futureResult()(ExecutionContext.parasitic))(workers), timeout)
        calls.get() shouldBe 1
        joined.isCompleted shouldBe false

        release.countDown()
        (Await.result(first, timeout) should be).theSameInstanceAs(joined)
        attempt.failure(failure)
        (Await.result(joined.failed, timeout) should be).theSameInstanceAs(failure)

        val retry = evaluator.futureResult()(ExecutionContext.parasitic)
        Await.result(retry, timeout) shouldBe "prepared"
        (evaluator.futureResult() should be).theSameInstanceAs(retry)
        calls.get() shouldBe 2
      } finally {
        release.countDown()
        workers.shutdownNow()
      }
    }
    "not store a failed eval result" in {
      val eval = new EvalThatFailsFirstTime
      val lazyEval = RetryableFutureEval(() => Future(eval.getResult()))
      val res1 = Await.ready(lazyEval.futureResult(), timeout)
      res1.value.get.isFailure shouldBe true
      eventually {
        // 2nd call should succeed but the cached result is removed asynchronously so we need to retry
        val res2 = Await.ready(lazyEval.futureResult(), timeout)
        res2.value.get.isSuccess shouldBe true
      }
    }
  }

  "RetryableFutureEval.singleFlight" should {
    "let a second caller join before evaluation returns, and release both callers if it throws" in {
      val workers = ExecutionContext.fromExecutorService(Executors.newFixedThreadPool(2))
      val entered = new CountDownLatch(1)
      val release = new CountDownLatch(1)
      val calls = new AtomicInteger()
      val failure = new IllegalStateException("evaluation throws before returning a future")
      val lazyEval = RetryableFutureEval.singleFlight(() => {
        if (calls.incrementAndGet() == 1) {
          entered.countDown()
          release.await()
          throw failure
        }
        Future.successful("prepared")
      })

      try {
        val first = Future(lazyEval.futureResult())(workers)
        entered.await(timeout.toMillis, TimeUnit.MILLISECONDS) shouldBe true

        // The second invocation must return the reservation while the first evaluation is still blocked.
        val joined = Await.result(Future(lazyEval.futureResult())(workers), timeout)
        first.isCompleted shouldBe false
        joined.isCompleted shouldBe false
        calls.get() shouldBe 1

        release.countDown()
        Await.result(first.failed, timeout) shouldBe failure
        Await.result(joined.failed, timeout) shouldBe failure

        val retry = lazyEval.futureResult()
        Await.result(retry, timeout) shouldBe "prepared"
        (lazyEval.futureResult() eq retry) shouldBe true
        calls.get() shouldBe 2
      } finally {
        release.countDown()
        workers.shutdown()
      }
    }
  }

  private class EvalThatFailsFirstTime {
    private var initialized = false
    def getResult(): Boolean = {
      if (!initialized) {
        initialized = true
        throw new IllegalStateException("fails on first call")
      }
      initialized
    }
  }
}
