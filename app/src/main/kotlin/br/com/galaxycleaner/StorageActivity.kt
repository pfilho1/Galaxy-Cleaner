package br.com.galaxycleaner

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import br.com.galaxycleaner.core.*
import java.util.concurrent.Executors
import java.util.concurrent.Future

class StorageActivity : Activity() {
    private val ui by lazy { AppUi(this) }
    private val inventory by lazy { StorageInventory(Environment.getExternalStorageDirectory()) }
    private val worker=Executors.newSingleThreadExecutor()
    private var task:Future<*>?=null
    private var generation=0
    private var busy=false
    private var deleting=false
    private var items=emptyList<StorageItem>()
    private var shown=emptyList<StorageItem>()
    private val selected=linkedSetOf<String>()
    private val adapter=Rows()
    private lateinit var summary:TextView
    private lateinit var heading:TextView
    private lateinit var status:TextView
    private lateinit var picked:TextView
    private lateinit var scan:Button
    private lateinit var erase:Button
    private lateinit var types:Spinner
    private lateinit var ages:Spinner
    private lateinit var list:ListView

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root=ui.root();setContentView(root);root.requestApplyInsets()
        heading=ui.text("Análise do armazenamento",23,bold=true);root.addView(heading,ui.full())
        summary=ui.text("Nenhuma análise realizada",14).apply {setPadding(ui.dp(12),ui.dp(12),ui.dp(12),ui.dp(12));background=ui.rounded()}
        root.addView(summary,ui.full())
        val filters=LinearLayout(this)
        types=spinner(listOf("Todos os tipos")+FileKind.entries.map {it.label})
        ages=spinner(listOf("Todas as datas","Mais de 30 dias","Mais de 90 dias","Mais de 180 dias"))
        filters.addView(types,LinearLayout.LayoutParams(0,ui.dp(48),1f));filters.addView(ages,LinearLayout.LayoutParams(0,ui.dp(48),1f))
        root.addView(filters)
        scan=ui.button("Analisar pastas públicas") {if(busy&&!deleting)cancelScan() else analyze()}
        root.addView(scan,ui.full(48))
        status=ui.text("Nada vem selecionado. Backups e dados essenciais têm exclusão bloqueada.",12,ui.muted).apply {setPadding(0,ui.dp(8),0,ui.dp(8))}
        root.addView(status)
        val frame=FrameLayout(this)
        list=ListView(this).apply {adapter=this@StorageActivity.adapter;dividerHeight=ui.dp(1)}
        val empty=ui.text("Os arquivos aparecerão aqui.\nUse Ver para conferir o conteúdo, a origem e a proteção.",14,ui.muted).apply {gravity=Gravity.CENTER;setPadding(ui.dp(10),ui.dp(10),ui.dp(10),ui.dp(10))}
        frame.addView(list,FrameLayout.LayoutParams(-1,-1));frame.addView(empty,FrameLayout.LayoutParams(-1,-1));list.emptyView=empty
        root.addView(frame,LinearLayout.LayoutParams(-1,0,1f))
        picked=ui.text("Nenhum arquivo selecionado",13,ui.muted).apply {setPadding(0,ui.dp(8),0,ui.dp(4))};root.addView(picked)
        erase=ui.button("Revisar exclusão",true){confirm()};root.addView(erase,ui.full(48))
        val listener=object:AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){selected.clear();filter()}
            override fun onNothingSelected(parent:AdapterView<*>?){}
        }
        types.onItemSelectedListener=listener;ages.onItemSelectedListener=listener
        compactLayout();controls()
    }
    override fun onConfigurationChanged(config:Configuration){super.onConfigurationChanged(config);compactLayout()}
    private fun compactLayout(){
        val visibility=if(resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE)View.GONE else View.VISIBLE
        heading.visibility=visibility;summary.visibility=visibility;status.visibility=visibility
    }
    override fun onResume(){super.onResume();if(::erase.isInitialized&&!Environment.isExternalStorageManager()){items=emptyList();selected.clear();filter();status.text="Volte à tela inicial e permita o acesso aos arquivos."};if(::erase.isInitialized)controls()}
    override fun onDestroy(){generation++;worker.shutdownNow();super.onDestroy()}
    private fun spinner(values:List<String>)=Spinner(this).apply {
        adapter=ArrayAdapter(this@StorageActivity,android.R.layout.simple_spinner_item,values).apply {setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)}
        contentDescription=values.first()
    }
    private fun filter(){
        val kind=FileKind.entries.getOrNull(types.selectedItemPosition-1)
        val days=listOf(0,30,90,180)[ages.selectedItemPosition.coerceAtLeast(0)]
        val cutoff=System.currentTimeMillis()-days*86_400_000L
        shown=items.filter {(kind==null||it.kind==kind)&&(days==0||(it.modified>0&&it.modified<cutoff))}
        summary.text="${ui.size(shown.sumOf {it.size})} analisados · ${shown.size} arquivo(s)\n${shown.count {!it.deletable}} com exclusão bloqueada no filtro atual"
        adapter.notifyDataSetChanged();selection()
    }
    private fun selection(){
        val files=shown.filter {it.path in selected&&it.deletable}
        picked.text=if(files.isEmpty())"Nenhum arquivo selecionado" else "${files.size} selecionado(s) · ${ui.size(files.sumOf {it.size})}"
        if(::erase.isInitialized)erase.isEnabled=!busy&&files.isNotEmpty()&&Environment.isExternalStorageManager()
    }
    private fun controls(){
        types.isEnabled=!busy;ages.isEnabled=!busy
        scan.isEnabled=!deleting&&Environment.isExternalStorageManager()
        scan.text=when {deleting->"Excluindo seleção…";busy->"Cancelar análise";else->"Analisar pastas públicas"}
        adapter.notifyDataSetChanged();selection()
    }
    private fun cancelScan(){generation++;task?.cancel(true);busy=false;status.text="Análise cancelada. Nenhum arquivo apagado.";controls()}
    private fun analyze(){
        if(!Environment.isExternalStorageManager())return
        busy=true;selected.clear();items=emptyList();filter();controls();status.text="Analisando pastas públicas. Áreas privadas e do sistema ficam fora."
        val ticket=++generation
        task=worker.submit {
            try {
                val result=inventory.scan()
                runOnUiThread {
                    if(ticket!=generation||isDestroyed)return@runOnUiThread
                    busy=false
                    items=if(Environment.isExternalStorageManager())result.files else emptyList()
                    status.text=if(result.warnings.isEmpty()&&!result.truncated)"Concluído. A origem é inferida pela pasta, não pelo nome do arquivo." else "Análise parcial. Toque aqui para ver os avisos."
                    status.setOnClickListener {if(result.warnings.isNotEmpty()||result.truncated)AlertDialog.Builder(this).setTitle("Avisos da análise").setMessage((result.warnings+if(result.truncated)listOf("Limite de 50.000 itens atingido.") else emptyList()).joinToString("\n")).setPositiveButton("Fechar",null).show()}
                    filter();controls()
                }
            }catch(_:Exception){runOnUiThread {if(ticket==generation&&!isDestroyed){busy=false;status.text="Não foi possível concluir. Verifique o acesso e tente novamente.";controls()}}}
        }
    }
    private fun confirm(){
        val snapshot=shown.filter {it.path in selected&&it.deletable}.toList()
        if(snapshot.isEmpty()||busy)return
        AlertDialog.Builder(this).setTitle("Excluir ${snapshot.size} arquivo(s)?")
            .setMessage("${ui.size(snapshot.sumOf {it.size})} selecionados\n\n${snapshot.take(6).joinToString("\n"){it.name}}${if(snapshot.size>6)"\n… e mais ${snapshot.size-6}" else ""}\n\nExclusão permanente, sem lixeira. Fotos, gravações e documentos podem ser únicos. Mídias apagadas podem deixar de abrir nas conversas. A origem e o tipo não garantem que o arquivo seja descartável.")
            .setNegativeButton("Voltar à revisão",null).setPositiveButton("Excluir permanentemente"){_,_->delete(snapshot)}.show()
    }
    private fun delete(snapshot:List<StorageItem>){
        busy=true;deleting=true;controls()
        task=worker.submit {
            val result=try {if(Environment.isExternalStorageManager())inventory.delete(snapshot,true) else InventoryDeletion(emptyList(),snapshot)}catch(_:Exception){InventoryDeletion(emptyList(),snapshot)}
            runOnUiThread {
                if(isDestroyed)return@runOnUiThread
                busy=false;deleting=false
                val removed=result.deleted.map {it.path}.toSet();items=items.filterNot {it.path in removed};selected.clear();filter();controls()
                status.text="${result.deleted.size} excluído(s); ${result.failed.size} não excluído(s)."
                AlertDialog.Builder(this).setTitle("Resultado da exclusão").setMessage("${result.deleted.size} arquivo(s) excluído(s), ${ui.size(result.deleted.sumOf {it.size})}.\n\n${result.failed.size} não excluído(s). Arquivos alterados, protegidos ou sem acesso são recusados. Analise novamente se necessário.").setPositiveButton("Entendi",null).show()
            }
        }
    }
    private inner class Rows:BaseAdapter(){
        override fun getCount()=shown.size
        override fun getItem(position:Int)=shown[position]
        override fun getItemId(position:Int)=position.toLong()
        override fun getView(position:Int,recycled:View?,parent:ViewGroup):View {
            val row=recycled as? LinearLayout?:LinearLayout(this@StorageActivity).apply {
                gravity=Gravity.CENTER_VERTICAL;setPadding(0,ui.dp(8),0,ui.dp(8))
                addView(CheckBox(this@StorageActivity),LinearLayout.LayoutParams(ui.dp(44),ui.dp(48)))
                val labels=LinearLayout(this@StorageActivity).apply {orientation=LinearLayout.VERTICAL
                    addView(ui.text("",15,bold=true).apply {maxLines=2});addView(ui.text("",12,ui.muted));addView(ui.text("",11,ui.mint).apply {maxLines=2});addView(ui.text("",11,ui.muted))}
                addView(labels,LinearLayout.LayoutParams(0,-2,1f));addView(ui.button("Ver"){},LinearLayout.LayoutParams(ui.dp(54),ui.dp(48)))
            }
            val item=getItem(position);val check=row.getChildAt(0) as CheckBox;val labels=row.getChildAt(1) as LinearLayout;val open=row.getChildAt(2) as Button
            (labels.getChildAt(0) as TextView).text=item.name
            (labels.getChildAt(1) as TextView).text="${ui.size(item.size)} · ${ui.date(item.modified)} · ${item.kind.label}"
            (labels.getChildAt(2) as TextView).text=item.origin
            (labels.getChildAt(3) as TextView).text=if(item.deletable)"Revisão e confirmação obrigatórias" else "PROTEGIDO / EXCLUSÃO BLOQUEADA"
            check.setOnCheckedChangeListener(null);check.isChecked=item.path in selected;check.isEnabled=!busy&&item.deletable
            check.contentDescription=if(item.deletable)"Selecionar ${item.name}" else "Exclusão bloqueada de ${item.name}"
            check.setOnCheckedChangeListener {_,checked->if(checked&&item.deletable)selected.add(item.path) else selected.remove(item.path);selection()}
            labels.setOnClickListener {if(check.isEnabled)check.isChecked=!check.isChecked else if(!busy)open.performClick()}
            open.isEnabled=!busy;open.contentDescription="Ver conteúdo e origem de ${item.name}"
            open.setOnClickListener {startActivity(Intent(this@StorageActivity,PreviewActivity::class.java).putExtra("path",item.path))}
            return row
        }
    }
}
