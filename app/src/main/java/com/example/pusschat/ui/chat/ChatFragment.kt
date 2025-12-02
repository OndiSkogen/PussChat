package com.example.pusschat.ui.chat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.pusschat.databinding.FragmentChatBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class ChatFragment : Fragment() {
    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val messagesAdapter = MessagesAdapter()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSendButton()
        loadMessages()
    }

    private fun setupRecyclerView() {
        binding.messagesRecyclerView.apply {
            layoutManager = LinearLayoutManager(context).apply {
                stackFromEnd = true
            }
            adapter = messagesAdapter
        }
    }

    private fun setupSendButton() {
        binding.sendButton.setOnClickListener {
            val messageText = binding.messageInput.text?.toString()?.trim()
            if (!messageText.isNullOrEmpty()) {
                sendMessage(messageText)
                binding.messageInput.text?.clear()
            }
        }
    }

    private fun sendMessage(text: String) {
        val currentUser = auth.currentUser ?: return
        val message = Message(
            text = text,
            senderId = currentUser.uid,
            senderName = currentUser.displayName ?: "Anonymous",
            timestamp = System.currentTimeMillis(),
            status = MessageStatus.SENDING
        )

        // Add message to adapter immediately
        messagesAdapter.addMessage(message)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Store message in Firestore
                val docRef = db.collection("messages")
                    .add(message.copy(status = MessageStatus.SENT))
                    .await()

                // Update message status in adapter
                withContext(Dispatchers.Main) {
                    messagesAdapter.updateMessageStatus(docRef.id, MessageStatus.SENT)
                }

                // Mark message as delivered for all users
                db.collection("messages")
                    .document(docRef.id)
                    .update("status", MessageStatus.DELIVERED)
                    .await()

                // Update message status in adapter
                withContext(Dispatchers.Main) {
                    messagesAdapter.updateMessageStatus(docRef.id, MessageStatus.DELIVERED)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    // Update message status to failed
                    messagesAdapter.updateMessageStatus(message.id, MessageStatus.FAILED)
                    Toast.makeText(context, "Failed to send message: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadMessages() {
        db.collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(context, "Failed to load messages: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                
                val messages = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Message::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                
                messagesAdapter.submitList(messages)
                binding.messagesRecyclerView.smoothScrollToPosition(messages.size - 1)
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

data class Message(
    val id: String = "",
    val text: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val timestamp: Long = 0,
    val status: MessageStatus = MessageStatus.SENT
)

enum class MessageStatus {
    SENDING,
    SENT,
    DELIVERED,
    FAILED
} 