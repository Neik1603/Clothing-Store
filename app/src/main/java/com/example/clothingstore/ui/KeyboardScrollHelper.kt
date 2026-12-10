package com.example.clothingstore.ui

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.textfield.TextInputLayout

/**
 * Hỗ trợ hiển thị thanh cuộn và tự cuộn ô nhập liệu lên trên bàn phím
 * khi bàn phím ảo che phần dưới màn hình (kể cả chế độ edge-to-edge trên Android 15+).
 */
object KeyboardScrollHelper {

    fun attach(root: View, scrollView: ScrollView) {
        scrollView.isVerticalScrollBarEnabled = true
        scrollView.isScrollbarFadingEnabled = false
        scrollView.scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY

        var lastImeBottom = 0
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottom = maxOf(sysBars.bottom, ime.bottom)
            v.setPadding(sysBars.left, sysBars.top, sysBars.right, bottom)

            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeVisible && ime.bottom > lastImeBottom) {
                scrollView.post { scrollFocusedIntoView(scrollView) }
            }
            lastImeBottom = ime.bottom
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun scrollFocusedIntoView(scrollView: ScrollView) {
        val focused = scrollView.findFocus() ?: return
        val target = findTextInputLayoutAncestor(focused, scrollView) ?: focused
        val extraBottom = (16 * scrollView.resources.displayMetrics.density).toInt()
        val rect = Rect(0, 0, target.width, target.height + extraBottom)
        target.requestRectangleOnScreen(rect, false)
    }

    private fun findTextInputLayoutAncestor(view: View, stopAt: ViewGroup): View? {
        var current = view.parent
        while (current is View && current !== stopAt) {
            if (current is TextInputLayout) return current
            current = current.parent
        }
        return null
    }
}
