package com.example.clothingstore.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.clothingstore.data.CustomerSummary
import com.example.clothingstore.databinding.ItemCustomerBinding

class CustomerAdapter(
    private val onClick: (CustomerSummary) -> Unit,
    private val onCall: (CustomerSummary) -> Unit
) : ListAdapter<CustomerSummary, CustomerAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<CustomerSummary>() {
        override fun areItemsTheSame(a: CustomerSummary, b: CustomerSummary) = a.id == b.id
        override fun areContentsTheSame(a: CustomerSummary, b: CustomerSummary) = a == b
    }

    inner class VH(val b: ItemCustomerBinding) : RecyclerView.ViewHolder(b.root)

    // Mỗi khách có một màu ảnh đại diện cố định theo tên
    private val palette = intArrayOf(
        0xFF2BB5A8.toInt(), 0xFF3F7FD0.toInt(), 0xFF8E5BB5.toInt(),
        0xFFF28C38.toInt(), 0xFFD94646.toInt(), 0xFF6B7F4E.toInt()
    )

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemCustomerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val c = getItem(position)
        holder.b.apply {
            tvAvatar.text = c.name.trim().firstOrNull()?.uppercase() ?: "?"
            tvAvatar.background.mutate().setTint(palette[(c.name.hashCode() and 0x7fffffff) % palette.size])
            tvName.text = c.name
            tvPhone.text = c.phone.ifBlank { "Chưa có số điện thoại" }
            tvAddress.text = c.address
            tvAddress.visibility = if (c.address.isBlank()) View.GONE else View.VISIBLE
            tvSpent.text = Money.format(c.totalSpent)
            tvOrders.text = if (c.orderCount > 0) "${c.orderCount} đơn" else "Chưa mua"
            btnCall.visibility = if (c.phone.isBlank()) View.GONE else View.VISIBLE
            btnCall.setOnClickListener { onCall(c) }
            root.setOnClickListener { onClick(c) }
        }
    }
}
