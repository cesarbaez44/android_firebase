package com.franlop.android_firebase.utils

import com.franlop.android_firebase.model.Note
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreManager {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Agregar una nota
    suspend fun addNote(note: Note) {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("No hay un usuario autenticado")

        firestore.collection("notes")
            .add(note.copy(userId = uid))
            .await()
    }

    // Actualizar una nota
    suspend fun updateNote(note: Note) {
        val id = note.id ?: return
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("No hay un usuario autenticado")

        firestore.collection("notes")
            .document(id)
            .set(note.copy(userId = uid))
            .await()
    }

    // Eliminar una nota
    suspend fun deleteNote(noteId: String) {
        firestore.collection("notes")
            .document(noteId)
            .delete()
            .await()
    }

    // Obtener las notas del usuario
    fun getNotesFlow(): Flow<List<Note>> = callbackFlow {

        val uid = auth.currentUser?.uid

        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val notesRef = firestore.collection("notes")
            .whereEqualTo("userId", uid)
            .orderBy("title")

        val subscription = notesRef.addSnapshotListener { snapshot, error ->

            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val notes = snapshot.documents.mapNotNull { document ->
                    document.toObject(Note::class.java)?.copy(id = document.id)
                }

                trySend(notes)
            }
        }

        awaitClose {
            subscription.remove()
        }
    }
}