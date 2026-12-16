package com.deniscerri.ytdl.ui.views

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.deniscerri.ytdl.R
import com.google.android.material.search.SearchView

/**
 * "Add download link" button of the Home empty state. It opens the real Home search / link
 * input (the same SearchView the search bar opens), so no fragment code has to know about it.
 */
class HomeAddLinkButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {

    init {
        setOnClickListener {
            rootView.findViewById<SearchView>(R.id.search_view)?.show()
        }
    }
}
