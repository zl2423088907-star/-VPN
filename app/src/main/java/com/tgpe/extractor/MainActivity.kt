package com.tgpe.extractor

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

data class ProxyItem(val type:String,val host:String,val port:Int,val user:String="",val pass:String="",val secret:String="",val source:String="") {
    fun key() = type+"|"+host.lowercase()+"|"+port+"|"+user+"|"+pass+"|"+secret
}
class MainActivity : Activity() {
    private val items = mutableListOf<ProxyItem>()
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var input:EditText
    private lateinit var output:TextView
    private lateinit var status:TextView
    private var pending = ""
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        load()
        ui()
        receive(intent)
        render()
    }
    override fun onNewIntent(intent:Intent) { super.onNewIntent(intent); setIntent(intent); receive(intent); render() }
    private fun ui() {
        val root=LinearLayout(this).apply { orientation=1; setPadding(22,22,22,16); setBackgroundColor(0xFFF5F7FB.toInt()) }
        root.addView(TextView(this).apply { text="TG Proxy Extractor"; textSize=24f; setTextColor(0xFF172033.toInt()) })
        root.addView(TextView(this).apply { text="Telegram 代理提取 · MTProto / SOCKS5"; textSize=13f })
        input=EditText(this).apply { hint="粘贴代理链接，或从 Telegram 分享到本应用"; minLines=3; gravity=Gravity.TOP; setBackgroundColor(-1) }
        root.addView(input,LinearLayout.LayoutParams(-1,120))
        root.addView(btn("解析并导入"){ parseAndAdd(input.text.toString()) })
        val r1=LinearLayout(this).apply { orientation=0 }
        r1.addView(btn("TCP 测速"){ testAll() },LinearLayout.LayoutParams(0,-2,1f))
        r1.addView(btn("导出 Clash"){ exportClash() },LinearLayout.LayoutParams(0,-2,1f))
        root.addView(r1)
        val r2=LinearLayout(this).apply { orientation=0 }
        r2.addView(btn("sing-box"){ exportSingBox("sing-box") },LinearLayout.LayoutParams(0,-2,1f))
        r2.addView(btn("Karing"){ exportSingBox("Karing") },LinearLayout.LayoutParams(0,-2,1f))
        r2.addView(btn("MTProto 链接"){ exportMtproto() },LinearLayout.LayoutParams(0,-2,1f))
        root.addView(r2)
        status=TextView(this).apply { textSize=13f; setPadding(0,10,0,10) }; root.addView(status)
        output=TextView(this).apply { textSize=14f; setTextColor(0xFF20283A.toInt()) }
        root.addView(ScrollView(this).apply { addView(output) },LinearLayout.LayoutParams(-1,0,1f))
        root.addView(btn("清空记录"){ items.clear(); save(); render() })
        setContentView(root)
    }
    private fun btn(s:String, f:()->Unit)=Button(this).apply { text=s; textSize=12f; setOnClickListener { f() } }
    private fun receive(i:Intent?) {
        if(i?.action==Intent.ACTION_SEND) i.getStringExtra(Intent.EXTRA_TEXT)?.let { input.setText(it); parseAndAdd(it) }
        i?.dataString?.let { input.setText(it); parseAndAdd(it) }
    }
    private fun decodeInput(value:String):String {
        var result=value.trim()
        repeat(2) {
            if (result.contains("%3A", true) || result.contains("%2F", true) || result.contains("%3F", true) || result.contains("%26", true)) {
                result=try { URLDecoder.decode(result.replace("+","%2B"), "UTF-8") } catch (_:Exception) { result }
            }
        }
        return result
    }
    private fun parseAndAdd(text:String) {
        val decoded=decodeInput(text)
        val parsed=mutableListOf<ProxyItem>()
        val pattern=Regex("(?:tg://proxy\\?[^\\s]+|https?://t\\.me/(?:proxy|socks)\\?[^\\s]+|socks5?://[^\\s]+)",RegexOption.IGNORE_CASE)
        pattern.findAll(decoded).forEach { match ->
            val candidate=match.value.trimEnd(',', ';', ')', ']', '}', '"', '\\'')
            parse(candidate)?.let { parsed.add(it) }
        }
        var added=0
        parsed.forEach { if(items.none { old->old.key()==it.key() }) { items.add(it); added++ } }
        save()
        status.text=if(parsed.isEmpty()) "没有识别到代理链接。请粘贴完整的 t.me/proxy?…、tg://proxy?… 或 socks5://… 链接。" else "识别 "+parsed.size+" 条，新增 "+added+" 条（已去重）"
        render()
    }
    private fun parse(s:String):ProxyItem? {
        return try {
            val u=Uri.parse(s); val scheme=u.scheme?.lowercase()
            if(scheme=="socks5" || scheme=="socks") {
                val h=u.host ?: return null; val p=u.port
                if(p !in 1..65535) return null
                val info=u.userInfo.orEmpty()
                ProxyItem("SOCKS5",h,p,info.substringBefore(':').takeIf { info.isNotEmpty() } ?: "",info.substringAfter(':',"").takeIf { info.contains(':') } ?: "",source=s)
            } else {
                val q=s.substringAfter('?', "")
                val m=q.split('&').mapNotNull { part-> val a=part.split('=',limit=2); if(a.size==2) URLDecoder.decode(a[0],"UTF-8") to URLDecoder.decode(a[1],"UTF-8") else null }.toMap()
                val h=m["server"] ?: return null; val p=m["port"]?.toIntOrNull() ?: return null
                if(p !in 1..65535) return null
                if(!m["secret"].isNullOrBlank()) ProxyItem("MTProto",h,p,secret=m["secret"]!!,source=s)
                else ProxyItem("SOCKS5",h,p,m["user"].orEmpty(),m["pass"].orEmpty(),source=s)
            }
        } catch(e:Exception) { null }
    }
    private fun render() {
        output.text=if(items.isEmpty()) "暂无代理。支持粘贴链接或从 Telegram 分享代理链接。" else items.mapIndexed { i,p ->
            (i+1).toString()+". ["+p.type+"] "+p.host+":"+p.port+
            if(p.type=="MTProto") "\n   Secret: "+p.secret.take(12)+"…" else if(p.user.isNotEmpty()) "\n   用户名: "+p.user else ""
        }.joinToString("\n\n")
    }
    private fun save() {
        val a=JSONArray()
        items.forEach { p-> a.put(JSONObject().put("type",p.type).put("host",p.host).put("port",p.port).put("user",p.user).put("pass",p.pass).put("secret",p.secret).put("source",p.source)) }
        getSharedPreferences("tgpe",0).edit().putString("items",a.toString()).apply()
    }
    private fun load() {
        try { val a=JSONArray(getSharedPreferences("tgpe",0).getString("items","[]")); for(i in 0 until a.length()) {
            val o=a.getJSONObject(i); items.add(ProxyItem(o.getString("type"),o.getString("host"),o.getInt("port"),o.optString("user"),o.optString("pass"),o.optString("secret"),o.optString("source")))
        } } catch(_:Exception) {}
    }
    private fun exportClash() {
        val list=items.filter { it.type=="SOCKS5" }
        val y=buildString { append("proxies:\n"); list.forEachIndexed { i,p->
            append("  - name: socks5-").append(i+1).append("\n    type: socks5\n    server: ").append(p.host).append("\n    port: ").append(p.port).append("\n")
            if(p.user.isNotBlank()) append("    username: ").append(p.user).append("\n")
            if(p.pass.isNotBlank()) append("    password: ").append(p.pass).append("\n")
        }; if(list.isEmpty()) append("  [] # no SOCKS5 nodes\n") }
        writeFile("tgpe-clash.yaml",y)
    }
    private fun exportSingBox(label:String) {
        val a=JSONArray()
        items.filter { it.type=="SOCKS5" }.forEachIndexed { i,p->
            val o=JSONObject().put("type","socks").put("tag","socks5-"+(i+1)).put("server",p.host).put("server_port",p.port)
            if(p.user.isNotBlank()) o.put("username",p.user); if(p.pass.isNotBlank()) o.put("password",p.pass); a.put(o)
        }
        writeFile("tgpe-"+label.lowercase()+".json",JSONObject().put("outbounds",a).toString(2))
    }
    private fun exportMtproto() {
        val s=items.filter { it.type=="MTProto" }.joinToString("\n") { it.source }
        writeFile("tgpe-mtproto-links.txt",if(s.isBlank()) "# no MTProto links\n" else s)
    }
    private fun writeFile(name:String,content:String) {
        pending=content
        val i=Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,name)
        startActivityForResult(i,9)
    }
    @Deprecated("Deprecated")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==9 && resultCode==RESULT_OK) data?.data?.let { uri-> contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(StandardCharsets.UTF_8)) }; status.text="文件已导出" }
    }
    private fun testAll() {
        if(items.isEmpty()) { status.text="请先导入代理"; return }
        status.text="正在测试 TCP 端口连通性…"
        executor.execute {
            val lines=items.map { p-> val t=System.currentTimeMillis(); val ok=try { Socket().use { it.connect(InetSocketAddress(p.host,p.port),3000) }; true } catch(_:Exception) { false }
                p.host+":"+p.port+"  "+if(ok) "TCP 可连接 · "+(System.currentTimeMillis()-t)+" ms" else "连接失败" }
            runOnUiThread { status.text=lines.joinToString("\n") }
        }
    }
    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
