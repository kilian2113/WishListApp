package es.ulpgc.wishlistapp.util

import com.google.android.gms.tasks.OnCompleteListener
import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk

fun <T> successTask(value: T?): Task<T> {
    val task = mockk<Task<T>>()
    every { task.isSuccessful } returns true
    every { task.result } returns value
    every { task.exception } returns null
    every { task.addOnCompleteListener(any<OnCompleteListener<T>>()) } answers {
        firstArg<OnCompleteListener<T>>().onComplete(task)
        task
    }
    every { task.addOnSuccessListener(any<OnSuccessListener<T>>()) } answers {
        firstArg<OnSuccessListener<T>>().onSuccess(value)
        task
    }
    every { task.addOnFailureListener(any<OnFailureListener>()) } returns task
    return task
}

fun <T> failureTask(exception: Exception): Task<T> {
    val task = mockk<Task<T>>()
    every { task.isSuccessful } returns false
    every { task.exception } returns exception
    every { task.addOnCompleteListener(any<OnCompleteListener<T>>()) } answers {
        firstArg<OnCompleteListener<T>>().onComplete(task)
        task
    }
    every { task.addOnSuccessListener(any<OnSuccessListener<T>>()) } returns task
    every { task.addOnFailureListener(any<OnFailureListener>()) } answers {
        firstArg<OnFailureListener>().onFailure(exception)
        task
    }
    return task
}

fun <T> neverCompletingTask(): Task<T> {
    val task = mockk<Task<T>>()
    every { task.addOnCompleteListener(any<OnCompleteListener<T>>()) } returns task
    return task
}

fun FirebaseFirestore.completeTransactionImmediately(transaction: Transaction) {
    every { runTransaction<Any?>(any()) } answers {
        val function = firstArg<Transaction.Function<Any?>>()
        try {
            successTask(function.apply(transaction))
        } catch (e: Exception) {
            failureTask(e)
        }
    }
}
