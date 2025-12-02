package com.example.pusschat.ui.chat

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.pusschat.databinding.ItemMessageBinding
import com.google.firebase.auth.FirebaseAuth

class MessagesAdapter : ListAdapter<Message, MessagesAdapter.MessageViewHolder>(MessageDiffCallback()) {

    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    private val messages = mutableListOf<Message>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val binding = ItemMessageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MessageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun addMessage(message: Message) {
        messages.add(message)
        submitList(messages.toList())
    }

    fun updateMessageStatus(messageId: String, status: MessageStatus) {
        val index = messages.indexOfFirst { it.id == messageId }
        if (index != -1) {
            messages[index] = messages[index].copy(status = status)
            submitList(messages.toList())
        }
    }

    inner class MessageViewHolder(
        private val binding: ItemMessageBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(message: Message) {
            binding.messageText.text = message.text
            binding.senderName.text = message.senderName

            // Show status indicator for sent messages
            if (message.senderId == currentUserId) {
                binding.statusIndicator.visibility = android.view.View.VISIBLE
                binding.statusIndicator.text = when (message.status) {
                    MessageStatus.SENDING -> "Sending..."
                    MessageStatus.SENT -> "Sent"
                    MessageStatus.DELIVERED -> "Delivered"
                    MessageStatus.FAILED -> "Failed to send"
                }
            } else {
                binding.statusIndicator.visibility = android.view.View.GONE
            }

            // Align messages based on sender
            val isCurrentUser = message.senderId == currentUserId
            val params = binding.messageCard.layoutParams as ViewGroup.MarginLayoutParams
            params.marginStart = if (isCurrentUser) 64 else 16
            params.marginEnd = if (isCurrentUser) 16 else 64
            binding.messageCard.layoutParams = params
        }
    }
}

class MessageDiffCallback : DiffUtil.ItemCallback<Message>() {
    override fun areItemsTheSame(oldItem: Message, newItem: Message): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Message, newItem: Message): Boolean {
        return oldItem == newItem
    }
} 