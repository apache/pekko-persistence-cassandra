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

import java.util.concurrent.atomic.AtomicReference

import scala.annotation.tailrec
import scala.concurrent.{ ExecutionContext, Future, Promise }
import scala.util.Failure

import org.apache.pekko.annotation.InternalApi

@InternalApi
private[cassandra] object RetryableFutureEval {
  def apply[T](evalFunction: () => Future[T]): RetryableFutureEval[T] = new RetryableFutureEval[T](evalFunction)

  /** Reserve the shared future before evaluating; failed attempts can be retried after cleanup. */
  def singleFlight[T](evalFunction: () => Future[T]): SingleFlight[T] = new SingleFlight[T](evalFunction)

  final class SingleFlight[T] private[RetryableFutureEval] (evalFunction: () => Future[T]) {
    private val instance = new AtomicReference[Future[T]]()

    @tailrec
    def futureResult()(implicit ec: ExecutionContext): Future[T] = {
      val cached = instance.get()
      if (cached != null) cached
      else {
        val promise = Promise[T]()
        val result = promise.future
        if (instance.compareAndSet(null, result)) {
          try promise.completeWith(evalFunction())
          catch {
            case error: Throwable =>
              // Do not leave any caller waiting indefinitely if evaluation throws instead of returning a Future.
              instance.compareAndSet(result, null)
              promise.tryFailure(error)
              throw error
          }
          result.onComplete {
            case _: Failure[T] => instance.compareAndSet(result, null)
            case _             =>
          }
          result
        } else futureResult()
      }
    }
  }
}

/**
 * An internal utility class that lazily creates an instance of T but that can recover if the evalFunction fails.
 *
 * It does not guarantee that the evalFunction succeeds only once.
 *
 * This class is not recommended for non-Pekko usage.
 */
@InternalApi
private[cassandra] class RetryableFutureEval[T](evalFunction: () => Future[T]) {
  private val instance = new AtomicReference[Future[T]]()

  def futureResult()(implicit ec: ExecutionContext): Future[T] = {
    val f = instance.get()
    if (f == null) {
      val result = evalFunction()
      instance.set(result)
      result.onComplete {
        case _: Failure[T] => instance.set(null)
        case _             =>
      }
      result
    } else {
      f
    }
  }
}
