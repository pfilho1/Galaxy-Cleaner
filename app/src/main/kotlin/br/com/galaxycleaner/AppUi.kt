package br.com.galaxycleaner

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.format.DateFormat
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Date
import java.util.Locale

internal class AppUi(private val activity: Activity) {
    val ink = Color.rgb(239,246,248)
    val muted = Color.rgb(174,192,201)
    val mint = Color.rgb(143,229,203)
    val panel = Color.rgb(26,43,53)
    fun dp(value:Int)=(value*activity.resources.displayMetrics.density).toInt()
    fun root()=LinearLayout(activity).apply {
        orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.rgb(16,27,34))
        setOnApplyWindowInsetsListener { view,insets ->
            val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(dp(16)+bars.left,dp(10)+bars.top,dp(16)+bars.right,dp(10)+bars.bottom);insets
        }
    }
    fun text(value:String,size:Int=14,color:Int=ink,bold:Boolean=false)=TextView(activity).apply {
        text=value;textSize=size.toFloat();setTextColor(color)
        if(bold)setTypeface(typeface,Typeface.BOLD)
    }
    fun button(value:String,danger:Boolean=false,action:()->Unit)=Button(activity).apply {
        text=value;isAllCaps=false;textSize=14f
        setTextColor(if(danger)Color.rgb(255,213,207) else mint)
        backgroundTintList=android.content.res.ColorStateList.valueOf(if(danger)Color.rgb(76,40,43) else panel)
        setOnClickListener { action() }
    }
    fun rounded()=GradientDrawable().apply {setColor(panel);cornerRadius=dp(16).toFloat()}
    fun date(time:Long)=if(time<=0)"Data desconhecida" else DateFormat.getDateFormat(activity).format(Date(time))
    fun size(bytes:Long):String {
        if(bytes<1024)return "$bytes B"
        val units=arrayOf("KB","MB","GB","TB");var number=bytes/1024.0;var index=0
        while(number>=1024&&index<units.lastIndex){number/=1024;index++}
        return String.format(Locale.forLanguageTag("pt-BR"),"%.1f %s",number,units[index])
    }
    fun full(height:Int=-2)=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,if(height<0)height else dp(height))
}
