package br.com.galaxycleaner

import android.app.AlertDialog
import android.os.Environment
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ListView
import android.widget.TextView
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],shadows=[PermissionEnvironmentShadow::class])
class StorageFlowTest {
    private val fixtures=mutableListOf<File>()
    @Before fun setup(){StorageAccess.setGranted(true)}
    @After fun cleanup(){fixtures.forEach {it.delete()};StorageAccess.setGranted(false)}
    private fun fixture(path:String)=File(Environment.getExternalStorageDirectory(),path).apply {parentFile!!.mkdirs();writeText("fixture");fixtures.add(this)}
    private fun views(root:View):List<View> = listOf(root)+if(root is ViewGroup)(0 until root.childCount).flatMap {views(root.getChildAt(it))} else emptyList()
    private fun button(activity:StorageActivity,title:String)=views(activity.window.decorView).filterIsInstance<Button>().first {it.text.toString()==title}
    private fun settle(condition:()->Boolean){val until=System.currentTimeMillis()+8000;do{shadowOf(Looper.getMainLooper()).idle();if(condition())return;Thread.sleep(20)}while(System.currentTimeMillis()<until);fail("Análise não terminou")}
    @Test fun analysisShowsOriginAndProtectsBackupEvenWhenPhotoCanBeDeleted(){
        val photo=fixture("DCIM/Camera/storage-flow-photo.jpg")
        val backup=fixture("Download/storage-flow-backup.zip")
        val controller=Robolectric.buildActivity(StorageActivity::class.java).setup();val activity=controller.get()
        val list=views(activity.window.decorView).filterIsInstance<ListView>().single()
        button(activity,"Analisar pastas públicas").performClick()
        settle {list.adapter.count==2}
        var photoCheck:CheckBox?=null
        for(index in 0 until list.adapter.count){
            val row=list.adapter.getView(index,null,list)
            val texts=views(row).filterIsInstance<TextView>().map {it.text.toString()}
            val check=views(row).filterIsInstance<CheckBox>().single()
            if(texts.contains(backup.name)){assertFalse(check.isEnabled);assertTrue(texts.any {it.contains("BLOQUEADA")})}
            if(texts.contains(photo.name)){assertTrue(check.isEnabled);assertTrue(texts.any {it.contains("Pasta da câmera")});photoCheck=check}
        }
        assertNotNull(photoCheck);photoCheck!!.isChecked=true
        button(activity,"Revisar exclusão").performClick()
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        assertTrue(photo.exists()&&backup.exists())
        button(activity,"Revisar exclusão").performClick()
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        settle {!photo.exists()&&list.adapter.count==1}
        assertTrue(backup.exists());controller.pause().stop().destroy()
    }
    @Test fun backupPreviewShowsExplanationWithoutOpeningOrSharingContent(){
        val backup=fixture("Download/storage-preview-backup.zip")
        val controller=Robolectric.buildActivity(PreviewActivity::class.java,android.content.Intent().putExtra("path",backup.absolutePath)).setup()
        val activity=controller.get()
        val texts=views(activity.window.decorView).filterIsInstance<TextView>().map {it.text.toString()}
        assertTrue(texts.any {it.contains("Protegido:")})
        assertTrue(texts.any {it.contains("Somente informações")})
        assertFalse(texts.contains("Abrir em outro aplicativo"))
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }
    @Test fun providerCannotShareProtectedBackupButCanReadPublicDocument(){
        val backup=fixture("Download/storage-provider-backup.zip")
        val document=fixture("Documents/storage-provider.txt")
        fun uri(file:File)=android.net.Uri.Builder().scheme("content").authority("br.com.galaxycleaner.preview").appendPath("file").appendQueryParameter("file",file.absolutePath).build()
        val provider=PreviewProvider()
        assertThrows(java.io.FileNotFoundException::class.java){provider.openFile(uri(backup),"r")}
        android.os.ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(uri(document),"r")).bufferedReader().use {assertEquals("fixture",it.readText())}
    }
    @Test @Config(qualifiers="w800dp-h360dp-land")
    fun landscapeKeepsFileListUsable(){
        fixture("DCIM/Camera/landscape-test.jpg")
        val controller=Robolectric.buildActivity(StorageActivity::class.java).setup();val activity=controller.get()
        val list=views(activity.window.decorView).filterIsInstance<ListView>().single()
        button(activity,"Analisar pastas públicas").performClick()
        settle {list.adapter.count==1}
        val decor=activity.window.decorView
        val density=activity.resources.displayMetrics.density
        decor.measure(View.MeasureSpec.makeMeasureSpec((800*density).toInt(),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec((360*density).toInt(),View.MeasureSpec.EXACTLY))
        decor.layout(0,0,decor.measuredWidth,decor.measuredHeight)
        assertTrue("Altura útil da lista: ${list.height/density} dp; mínimo esperado: 96 dp",list.height>=96*density)
        controller.pause().stop().destroy()
    }
}
