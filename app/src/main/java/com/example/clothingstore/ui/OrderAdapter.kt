package com.example.clothingstore.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.clothingstore.data.Order
import com.example.clothingstore.databinding.ItemOrderBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderAdapter(
    private val onClick: (Order) -> Unit
) : ListAdapter<Order, OrderAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(a: Order, b: Order) = a.id == b.id
        override fun areContentsTheSame(a: Order, b: Order) = a == b
    }

    inner class VH(val b: ItemOrderBinding) : RecyclerView.ViewHolder(b.root)

    private val dateFmt = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemOrderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val o = getItem(position)
        holder.b.apply {
            tvOrderId.text = "Hóa đơn #${o.id}"
            tvCustomer.text = if (o.customerName.isNotBlank()) o.customerName else "Khách lẻ"
            tvDate.text = dateFmt.format(Date(o.createdAt)) + " • " + o.paymentMethod
            tvTotal.text = Money.format(o.total)
            root.setOnClickListener { onClick(o) }
        }
    }
}
