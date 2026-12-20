package br.com.galaxycleaner

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.view.View
import android.widget.*
import br.com.galaxycleaner.core.*
import java.io.File
import java.util.concurrent.Executors

class PreviewActivity:Activity(){
    private val ui by lazy {AppUi(this)}
    private val worker=Executors.newSingleThreadExecutor()
    private var player:MediaPlayer?=null
    private var video:VideoView?=null
    private var generation=0
    private var bitmap:Bitmap?=null
    private lateinit var content:LinearLayout
    private lateinit var previewStatus:TextView
    private val inventory by lazy {StorageInventory(Environment.getExternalStorageDirectory())}
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val root=ui.root();setContentView(root);root.requestApplyInsets()
        root.addView(ui.button("Voltar à análise"){finish()},ui.full(44))
        val scroll=ScrollView(this);content=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL};scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val path=intent.getStringExtra("path")
        val item=if(path!=null&&Environment.isExternalStorageManager())inventory.describe(File(path)) else null
        if(item==null){content.addView(ui.text("Arquivo indisponível. Verifique o acesso e faça uma nova análise."));return}
        content.addView(ui.text(item.name,21,bold=true).apply {setPadding(0,ui.dp(12),0,ui.dp(8))})
        content.addView(ui.text("${item.kind.label} · ${ui.size(item.size)}\nÚltima modificação: ${ui.date(item.modified)}",14,ui.muted))
        content.addView(ui.text("Origem / localização",16,bold=true).apply {setPadding(0,ui.dp(14),0,ui.dp(4))})
        content.addView(ui.text(item.origin))
        content.addView(ui.text(item.location,12,ui.muted).apply {setTextIsSelectable(true);setPadding(0,ui.dp(5),0,ui.dp(10))})
        content.addView(ui.text(item.explanation,14,if(item.deletable)ui.muted else ui.mint))
        previewStatus=ui.text("",13,ui.muted).apply {setPadding(0,ui.dp(12),0,ui.dp(8))};content.addView(previewStatus)
        if(!item.previewable){previewStatus.text=if(item.deletable)"Não há prévia de conteúdo para este formato. Confira o nome, a localização e a finalidade antes de decidir." else "Somente informações do arquivo. O conteúdo não será aberto nem compartilhado; exclusão bloqueada nesta seção.";return}
        val file=File(item.path)
        when {
            item.kind==FileKind.PHOTO->image(item)
            item.kind==FileKind.VIDEO->video(item)
            item.kind==FileKind.AUDIO->audio(item)
            file.extension.equals("pdf",true)->pdf(item)
            file.extension.lowercase() in setOf("txt","md","csv")->text(item)
            else->{previewStatus.text="Este formato não tem prévia interna. Confira o conteúdo em um aplicativo compatível antes de decidir.";external(item)}
        }
    }
    private fun stillAvailable(item:StorageItem):Boolean {
        if(!Environment.isExternalStorageManager())return false
        val current=inventory.describe(File(item.path))?:return false
        return current.previewable&&current.size==item.size&&current.modified==item.modified
    }
    private fun uri(item:StorageItem)=Uri.Builder().scheme("content").authority("$packageName.preview").appendPath("file").appendQueryParameter("file",item.path).build()
    private fun image(item:StorageItem){
        previewStatus.text="Carregando prévia estática…"
        val image=ImageView(this).apply {adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Prévia de ${item.name}"}
        content.addView(image,ui.full(340))
        val ticket=++generation
        worker.submit {
            val loaded=try {
                if(!stillAvailable(item))null else {
                    val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true};BitmapFactory.decodeFile(item.path,bounds)
                    val options=BitmapFactory.Options().apply {inSampleSize=1;while(bounds.outWidth/inSampleSize>1400||bounds.outHeight/inSampleSize>1400)inSampleSize*=2}
                    val source=BitmapFactory.decodeFile(item.path,options)
                    if(source==null)null else {
                        val orientation=try {ExifInterface(item.path).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)}catch(_:Exception){ExifInterface.ORIENTATION_NORMAL}
                        val matrix=Matrix()
                        when(orientation){ExifInterface.ORIENTATION_ROTATE_90->matrix.postRotate(90f);ExifInterface.ORIENTATION_ROTATE_180->matrix.postRotate(180f);ExifInterface.ORIENTATION_ROTATE_270->matrix.postRotate(270f);ExifInterface.ORIENTATION_FLIP_HORIZONTAL->matrix.postScale(-1f,1f);ExifInterface.ORIENTATION_FLIP_VERTICAL->matrix.postScale(1f,-1f)}
                        if(matrix.isIdentity)source else Bitmap.createBitmap(source,0,0,source.width,source.height,matrix,true).also {if(it!==source)source.recycle()}
                    }
                }
            }catch(_:Exception){null}catch(_:OutOfMemoryError){null}
            runOnUiThread {if(isDestroyed||ticket!=generation){loaded?.recycle();return@runOnUiThread};bitmap=loaded;image.setImageBitmap(loaded);previewStatus.text=if(loaded==null)"Não foi possível decodificar a imagem. Isso não indica que o arquivo seja descartável." else "Prévia estática. A imagem original não é modificada."}
        }
    }
    private fun audio(item:StorageItem){
        previewStatus.text="Preparando áudio…"
        val play=ui.button("Reproduzir áudio"){};play.isEnabled=false;content.addView(play,ui.full(48))
        val media=MediaPlayer();player=media
        media.setOnPreparedListener {previewStatus.text="Áudio pronto · duração ${it.duration/1000} s. Use o botão para ouvir.";play.isEnabled=true}
        media.setOnCompletionListener {play.text="Reproduzir áudio"}
        media.setOnErrorListener {_,_,_->play.isEnabled=false;previewStatus.text="Não foi possível reproduzir este áudio.";true}
        play.setOnClickListener {try {if(media.isPlaying){media.pause();play.text="Continuar áudio"}else{media.start();play.text="Pausar áudio"}}catch(_:IllegalStateException){previewStatus.text="Áudio indisponível."}}
        try {if(!stillAvailable(item))throw IllegalStateException();media.setDataSource(this,uri(item));media.prepareAsync()}catch(_:Exception){previewStatus.text="Áudio indisponível ou alterado. Volte e analise novamente."}
    }
    private fun video(item:StorageItem){
        previewStatus.text="Preparando vídeo. A reprodução não começa automaticamente."
        val view=VideoView(this);video=view
        content.addView(view,ui.full(300))
        val controls=MediaController(this);controls.setAnchorView(view);view.setMediaController(controls)
        val play=ui.button("Reproduzir vídeo"){view.start();controls.show()};play.isEnabled=false;content.addView(play,ui.full(48))
        view.setOnPreparedListener {previewStatus.text="Vídeo pronto · duração ${it.duration/1000} s.";play.isEnabled=true;view.seekTo(1)}
        view.setOnErrorListener {_,_,_->play.isEnabled=false;previewStatus.text="Não foi possível reproduzir este vídeo.";true}
        if(stillAvailable(item))view.setVideoURI(uri(item))else previewStatus.text="Vídeo alterado ou sem acesso. Faça uma nova análise."
    }
    private fun text(item:StorageItem){
        previewStatus.text="Carregando início do texto…"
        val text=ui.text("",14).apply {setTextIsSelectable(true)};content.addView(text)
        val ticket=++generation
        worker.submit {
            val loaded=try {if(!stillAvailable(item))null else File(item.path).reader(Charsets.UTF_8).use {reader->val chars=CharArray(16_384);val read=reader.read(chars);if(read<0)"(Arquivo vazio)" else String(chars,0,read)}}catch(_:Exception){null}
            runOnUiThread {if(isDestroyed||ticket!=generation)return@runOnUiThread;text.text=loaded?:"";previewStatus.text=if(loaded==null)"Texto indisponível." else "Prévia de até 16 mil caracteres em UTF-8. O conteúdo original não é modificado."}
        }
    }
    private fun pdf(item:StorageItem){
        val page=ImageView(this).apply {adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Página do PDF"};content.addView(page,ui.full(390))
        var current=0;var count=0
        val row=LinearLayout(this)
        val previous=ui.button("Página anterior"){};val next=ui.button("Próxima página"){}
        row.addView(previous,LinearLayout.LayoutParams(0,ui.dp(48),1f));row.addView(next,LinearLayout.LayoutParams(0,ui.dp(48),1f));content.addView(row)
        fun load(){
            previous.isEnabled=false;next.isEnabled=false;previewStatus.text="Carregando PDF…"
            val ticket=++generation;val target=current
            worker.submit {
                var total=0
                val loaded=try {
                    if(!stillAvailable(item))null else ParcelFileDescriptor.open(File(item.path),ParcelFileDescriptor.MODE_READ_ONLY).use {descriptor->
                        PdfRenderer(descriptor).use {renderer->total=renderer.pageCount;renderer.openPage(target).use {pdfPage->
                            val width=1000;val height=(pdfPage.height.toDouble()/pdfPage.width*width).toInt().coerceIn(1,2400)
                            Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply {eraseColor(android.graphics.Color.WHITE);pdfPage.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)}
                        }}
                    }
                }catch(_:Exception){null}catch(_:OutOfMemoryError){null}
                runOnUiThread {
                    if(isDestroyed||ticket!=generation){loaded?.recycle();return@runOnUiThread}
                    bitmap=loaded;page.setImageBitmap(loaded);count=total
                    previewStatus.text=if(loaded==null)"PDF protegido por senha, alterado ou sem prévia disponível." else "Página ${current+1} de $count"
                    previous.isEnabled=loaded!=null&&current>0;next.isEnabled=loaded!=null&&current+1<count
                }
            }
        }
        previous.setOnClickListener {if(current>0){current--;load()}};next.setOnClickListener {if(current+1<count){current++;load()}};load()
    }
    private fun external(item:StorageItem){
        content.addView(ui.button("Abrir em outro aplicativo"){
            if(!stillAvailable(item)){previewStatus.text="Arquivo alterado ou sem acesso.";return@button}
            try {startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri(item),PreviewProvider.mime(File(item.path))).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))}
            catch(_:ActivityNotFoundException){previewStatus.text="Nenhum aplicativo compatível está instalado. O conteúdo não pôde ser verificado."}
            catch(_:SecurityException){previewStatus.text="Não foi possível conceder leitura deste arquivo."}
        },ui.full(48))
        content.addView(ui.text("O visualizador escolhido receberá acesso temporário de leitura a este arquivo.",12,ui.muted))
    }
    override fun onPause(){try {player?.pause()}catch(_:IllegalStateException){};video?.pause();super.onPause()}
    override fun onDestroy(){generation++;player?.release();video?.stopPlayback();worker.shutdownNow();bitmap=null;super.onDestroy()}
}
