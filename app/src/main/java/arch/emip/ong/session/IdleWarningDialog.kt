package arch.emip.ong.session

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Window
import android.widget.ImageView
import android.widget.TextView
import arch.emip.ong.R
import com.google.android.material.button.MaterialButton

/**
 * Idle warning dialog.
 *
 * Equivalent to SessionIdleWarning.vue in the web app.
 * Shows a countdown and requires manual "Rămâi Activ" acknowledgment.
 *
 * Two states:
 * - WARNING (yellow): "Ești inactiv de prea mult timp"
 * - CRITICAL (red): "Sesiune aproape expirată!"
 */
class IdleWarningDialog(
    context: Context,
    private val onStayActiveClicked: () -> Unit
) : Dialog(context) {

    private lateinit var tvTitle: TextView
    private lateinit var tvMessage: TextView
    private lateinit var tvCountdown: TextView
    private lateinit var ivIcon: ImageView
    private lateinit var btnStayActive: MaterialButton

    private var currentLevel: SessionMonitor.WarningLevel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_idle_warning)

        // Make dialog non-cancelable (user MUST click button)
        setCancelable(false)
        setCanceledOnTouchOutside(false)

        // Transparent background for rounded corners
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        // Wide dialog
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.85).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )

        // Bind views
        tvTitle = findViewById(R.id.tvWarningTitle)
        tvMessage = findViewById(R.id.tvWarningMessage)
        tvCountdown = findViewById(R.id.tvCountdown)
        ivIcon = findViewById(R.id.ivWarningIcon)
        btnStayActive = findViewById(R.id.btnStayActive)

        // Stay Active button
        btnStayActive.setOnClickListener {
            onStayActiveClicked()
        }
    }

    /**
     * Update the dialog for WARNING level (12 min idle).
     */
    fun showWarning(remainingSeconds: Int) {
        currentLevel = SessionMonitor.WarningLevel.WARNING

        tvTitle.text = "Ești inactiv"
        tvTitle.setTextColor(Color.parseColor("#F59E0B")) // Amber

        tvMessage.text = "Sesiunea ta va expira din cauza inactivității.\nApasă butonul pentru a rămâne conectat."

        tvCountdown.setTextColor(Color.parseColor("#F59E0B"))

        ivIcon.setImageResource(R.drawable.ic_clock)
        ivIcon.setColorFilter(Color.parseColor("#F59E0B"))

        btnStayActive.setBackgroundColor(Color.parseColor("#F59E0B"))
        btnStayActive.setTextColor(Color.WHITE)

        updateCountdown(remainingSeconds)

        if (!isShowing) show()
    }

    /**
     * Update the dialog for CRITICAL level (14 min idle).
     */
    fun showCritical(remainingSeconds: Int) {
        currentLevel = SessionMonitor.WarningLevel.CRITICAL

        tvTitle.text = "Sesiune aproape expirată!"
        tvTitle.setTextColor(Color.parseColor("#EF4444")) // Red

        tvMessage.text = "Vei fi deconectat automat foarte curând!\nApasă ACUM pentru a rămâne conectat."

        tvCountdown.setTextColor(Color.parseColor("#EF4444"))

        ivIcon.setImageResource(R.drawable.ic_error)
        ivIcon.setColorFilter(Color.parseColor("#EF4444"))

        btnStayActive.setBackgroundColor(Color.parseColor("#EF4444"))
        btnStayActive.setTextColor(Color.WHITE)

        updateCountdown(remainingSeconds)

        if (!isShowing) show()
    }

    /**
     * Update the countdown display (called every second).
     */
    fun updateCountdown(remainingSeconds: Int) {
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        tvCountdown.text = String.format("%d:%02d", minutes, seconds)
    }
}
