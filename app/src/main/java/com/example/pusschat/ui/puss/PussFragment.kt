package com.example.pusschat.ui.puss

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.pusschat.databinding.FragmentPussBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class PussFragment : Fragment() {
    private var _binding: FragmentPussBinding? = null
    private val binding get() = _binding!!
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val usersAdapter = UsersAdapter { user ->
        sendPussNotification(user.id)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPussBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        loadUsers()
    }

    private fun setupRecyclerView() {
        binding.usersRecyclerView.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = usersAdapter
        }
    }

    private fun loadUsers() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val currentUserId = auth.currentUser?.uid ?: return@launch
                val users = db.collection("users")
                    .whereNotEqualTo("id", currentUserId)
                    .get()
                    .await()
                    .toObjects(User::class.java)
                
                withContext(Dispatchers.Main) {
                    usersAdapter.submitList(users)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to load users: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun sendPussNotification(receiverId: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val currentUser = auth.currentUser ?: return@launch
                val senderName = db.collection("users")
                    .document(currentUser.uid)
                    .get()
                    .await()
                    .getString("name") ?: "Someone"

                // Get receiver's FCM token
                val receiverDoc = db.collection("users")
                    .document(receiverId)
                    .get()
                    .await()
                
                val receiverToken = receiverDoc.getString("fcmToken") ?: return@launch
                val receiverName = receiverDoc.getString("name") ?: "User"

                // Create puss record
                val pussData = mapOf(
                    "senderId" to currentUser.uid,
                    "receiverId" to receiverId,
                    "timestamp" to System.currentTimeMillis()
                )

                // Store puss in Firestore
                db.collection("pusses")
                    .add(pussData)
                    .await()

                // Send notification using Firebase Cloud Messaging
                val message = mapOf(
                    "to" to receiverToken,
                    "notification" to mapOf(
                        "title" to "Puss Notifikation",
                        "body" to "$senderName pussade dig!",
                        "click_action" to "FLUTTER_NOTIFICATION_CLICK"
                    ),
                    "data" to mapOf(
                        "type" to "puss",
                        "senderId" to currentUser.uid,
                        "senderName" to senderName
                    )
                )

                // Send notification using Firebase Cloud Functions
                // Note: You need to deploy a Cloud Function to handle this
                // The function should use the Firebase Admin SDK to send the notification
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Puss sent to $receiverName!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to send puss: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val fcmToken: String = "",
    val photoUrl: String = ""
) 