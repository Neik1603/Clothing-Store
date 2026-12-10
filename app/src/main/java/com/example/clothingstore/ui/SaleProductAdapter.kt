package com.example.clothingstore.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.clothingstore.data.Product
import com.example.clothingstore.databinding.ItemSaleProductBinding

class SaleProductAdapter(
    private val onAdd: (Product) -> Unit,
    private val onRemove: (Product) -> Unit
) : ListAdapter<Product, SaleProductAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(a: Product, b: Product) = a.id == b.id
        override fun areContentsTheSame(a: Product, b: Product) = a == b
    }

    inner class VH(val b: ItemSaleProductBinding) : RecyclerView.ViewHolder(b.root)

    private var cart: Map<Int, Int> = emptyMap()

    /** Cập nhật số lượng đang có trong giỏ để hiện trên từng thẻ. */
    fun setCart(map: Map<Int, Int>) {
        cart = map
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemSaleProductBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = getItem(position)
        val qty = cart[p.id] ?: 0
        val out = p.quantity <= 0
        holder.b.apply {
            tvName.text = p.name
            tvDetail.text = "Size ${p.size} • ${p.color}"
            tvPrice.text = Money.format(p.price)
            tvStock.text = if (out) "Hết hàng" else "Còn ${p.quantity}"
            tvStock.setTextColor(
                if (p.quantity <= LOW_STOCK) 0xFFD32F2F.toInt() else 0xFF388E3C.toInt()
            )
            root.alpha = if (out) 0.5f else 1f
            ImageStore.loadProduct(ivImage, p)

            val hasQty = qty > 0
            btnMinus.visibility = if (hasQty) View.VISIBLE else View.GONE
            tvQty.visibility = if (hasQty) View.VISIBLE else View.GONE
            tvQty.text = qty.toString()
            btnPlus.visibility = if (out) View.GONE else View.VISIBLE

            btnPlus.setOnClickListener { onAdd(p) }
            btnMinus.setOnClickListener { onRemove(p) }
            root.setOnClickListener { if (!out) onAdd(p) }
        }
    }
}