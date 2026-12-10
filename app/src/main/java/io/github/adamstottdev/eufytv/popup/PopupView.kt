package io.github.adamstottdev.eufytv.popup

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.adamstottdev.eufytv.R
import io.github.adamstottdev.eufytv.eufy.EventType

/**
 * The pop-up's content. While the livestream connects only a small card shows
 * ("Ringing" with a bell, "Motion", ...), placed where the pop-up will open.
 * The full-size pop-up with the live video appears with the first picture,
 * or when there is a message to show instead.
 */
@SuppressLint("ViewConstructor")
class PopupView(
    context: Context,
    label: String?,
    cardType: EventType,
    cameraName: String,
    /** Where the card sits in the pop-up's window: a top or bottom edge for picture-in-picture, the centre for full screen. */
    cardGravity: Int,
    private val onSurface: (Surface) -> Unit,
    private val onClose: () -> Unit,
) : FrameLayout(context) {

    private val dp = resources.displayMetrics.density
    private val video = TextureView(context)
    private val message = TextView(context)
    private val card: View
    private val tag: View?
    private val pulse: ValueAnimator
    private var revealed = false
    private var videoW = 0
    private var videoH = 0

    init {
        clipToOutline = true
        isFocusable = true
        isFocusableInTouchMode = true

        // The video plays from the start, but stays invisible until the pop-up is revealed.
        video.alpha = 0f
        addView(video, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER))
        video.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = onSurface(Surface(st))
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture) = true
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                if (!revealed || message.visibility == VISIBLE) post { showVideo() }
            }
        }

        message.apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
            val pad = (16 * dp).toInt()
            setPadding(pad, pad, pad, pad)
            visibility = GONE
        }
        addView(message, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        tag = label?.let {
            TextView(context).apply {
                text = it
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding((12 * dp).toInt(), (6 * dp).toInt(), (12 * dp).toInt(), (6 * dp).toInt())
                background = rounded(0x99000000.toInt(), 8f)
                visibility = GONE
            }
        }
        tag?.let {
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START)
            lp.setMargins((12 * dp).toInt(), 0, 0, (12 * dp).toInt())
            addView(it, lp)
        }

        val look = Look.of(cardType)
        val ring = View(context).apply { background = oval(look.accent) }
        val iconBox = FrameLayout(context).apply {
            val size = (40 * dp).toInt()
            addView(ring, LayoutParams(size, size, Gravity.CENTER))
            addView(View(context).apply { background = oval(look.tint) }, LayoutParams(size, size, Gravity.CENTER))
            addView(ImageView(context).apply {
                setImageResource(look.icon)
                imageTintList = ColorStateList.valueOf(look.accent)
            }, LayoutParams((20 * dp).toInt(), (20 * dp).toInt(), Gravity.CENTER))
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                setText(look.title)
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.popup_card_connecting, cameraName)
                setTextColor(0xFFA7AFBA.toInt())
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
        }
        card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
            background = rounded(0xFF16191F.toInt(), 12f).apply { setStroke(dp.toInt().coerceAtLeast(1), 0x14FFFFFF) }
            // Room for the pulse around the icon.
            clipChildren = false
            addView(iconBox, LinearLayout.LayoutParams((52 * dp).toInt(), (52 * dp).toInt()))
            addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (8 * dp).toInt()
            })
        }
        val centred = cardGravity == Gravity.CENTER
        val cardLp = if (centred) {
            LayoutParams((320 * dp).toInt(), LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        } else {
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, cardGravity)
        }
        addView(card, cardLp)

        // The ring around the icon grows and fades, over and over, while connecting.
        pulse = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val f = it.animatedValue as Float
                val s = 1f + 0.3f * f
                ring.scaleX = s
                ring.scaleY = s
                ring.alpha = 0.6f * (1f - f)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!revealed) pulse.start()
    }

    override fun onDetachedFromWindow() {
        pulse.cancel()
        super.onDetachedFromWindow()
    }

    /** Shows the full-size pop-up with [text] in place of the video. */
    fun showMessage(text: String) {
        post {
            reveal()
            message.text = text
            message.visibility = VISIBLE
        }
    }

    private fun showVideo() {
        reveal()
        message.visibility = GONE
        video.alpha = 1f
    }

    /** Swaps the small card for the full-size pop-up. */
    private fun reveal() {
        if (revealed) return
        revealed = true
        pulse.cancel()
        card.visibility = GONE
        background = rounded(Color.BLACK, 12f)
        tag?.visibility = VISIBLE
    }

    /** Keeps the video's aspect ratio inside the pop-up. */
    fun setVideoSize(w: Int, h: Int) {
        post {
            videoW = w
            videoH = h
            requestLayout()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (videoW > 0 && videoH > 0) {
            val boxW = measuredWidth
            val boxH = measuredHeight
            val scale = minOf(boxW.toFloat() / videoW, boxH.toFloat() / videoH)
            val lp = video.layoutParams
            val w = (videoW * scale).toInt()
            val h = (videoH * scale).toInt()
            if (lp.width != w || lp.height != h) {
                lp.width = w
                lp.height = h
                video.layoutParams = lp
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_UP) onClose()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun rounded(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusDp * dp
    }

    private fun oval(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    /** The card's title, icon and colour for each kind of event. */
    private class Look(val title: Int, val icon: Int, val accent: Int) {
        val tint = (accent and 0x00FFFFFF) or 0x29000000

        companion object {
            private const val AMBER = 0xFFF5A524.toInt()
            private const val BLUE = 0xFF5AB0FF.toInt()

            fun of(type: EventType) = when (type) {
                EventType.RING -> Look(R.string.popup_card_ring, R.drawable.ic_event_ring, AMBER)
                EventType.MOTION -> Look(R.string.popup_card_motion, R.drawable.ic_event_motion, BLUE)
                EventType.PERSON -> Look(R.string.popup_card_person, R.drawable.ic_event_person, BLUE)
                EventType.LIVE -> Look(R.string.popup_card_live, R.drawable.ic_event_live, BLUE)
                EventType.TEST -> Look(R.string.popup_card_test, R.drawable.ic_event_ring, AMBER)
            }
        }
    }
}
