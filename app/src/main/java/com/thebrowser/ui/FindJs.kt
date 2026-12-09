package com.thebrowser.ui

import org.json.JSONObject

/**
 * Find in page, done with a small script instead of the built-in finder, because the built-in one always paints
 * its matches orange. This one highlights with a colour you choose; the match you are on is stronger.
 * It searches text on the page itself (not inside embedded frames).
 */
object FindJs {
    /** colour name -> (all matches, current match) */
    val palette: Map<String, Pair<String, String>> = linkedMapOf(
        "orange" to ("#FFB74D" to "#FB8C00"),
        "yellow" to ("#FFF176" to "#FDD835"),
        "green" to ("#A5D6A7" to "#43A047"),
        "blue" to ("#90CAF9" to "#1E88E5"),
        "pink" to ("#F8BBD0" to "#EC407A"),
        "purple" to ("#CE93D8" to "#8E24AA"),
    )

    fun coloursFor(name: String): Pair<String, String> = palette[name] ?: palette.getValue("orange")

    private const val CORE = "window.__tbFind=window.__tbFind||{};var F=window.__tbFind;" +
        "F.clear=function(){document.querySelectorAll('mark.__tbf').forEach(function(m){var p=m.parentNode;if(!p)return;p.replaceChild(document.createTextNode(m.textContent),m);p.normalize();});F.list=[];F.i=-1;};" +
        "F.go=function(d,cur){if(!F.list.length)return 0;if(F.i>=0&&F.list[F.i]){F.list[F.i].style.background=F.all;F.list[F.i].style.outline='none';}" +
        "F.i=(F.i+d+F.list.length)%F.list.length;var m=F.list[F.i];m.style.background=cur||F.cur;m.style.outline='2px solid '+(cur||F.cur);m.scrollIntoView({block:'center',inline:'nearest'});return F.i+1;};"

    private fun q(s: String) = JSONObject.quote(s)

    fun search(query: String, colours: Pair<String, String>): String =
        "(function(){" + CORE + "F.clear();F.all=${q(colours.first)};F.cur=${q(colours.second)};var q=${q(query)};if(!q)return JSON.stringify([0,0]);" +
            "var ql=q.toLowerCase();var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,{acceptNode:function(n){var p=n.parentNode;if(!p)return NodeFilter.FILTER_REJECT;var t=p.nodeName;" +
            "if(t==='SCRIPT'||t==='STYLE'||t==='NOSCRIPT'||t==='TEXTAREA'||t==='MARK')return NodeFilter.FILTER_REJECT;return n.nodeValue.toLowerCase().indexOf(ql)>=0?NodeFilter.FILTER_ACCEPT:NodeFilter.FILTER_REJECT;}});" +
            "var nodes=[];while(w.nextNode())nodes.push(w.currentNode);nodes.forEach(function(n){var txt=n.nodeValue,low=txt.toLowerCase(),idx=0,pos,frag=document.createDocumentFragment();" +
            "while((pos=low.indexOf(ql,idx))>=0){if(pos>idx)frag.appendChild(document.createTextNode(txt.substring(idx,pos)));var m=document.createElement('mark');m.className='__tbf';" +
            "m.style.cssText='background:'+F.all+';color:inherit;padding:0;border-radius:2px';m.textContent=txt.substr(pos,q.length);frag.appendChild(m);F.list.push(m);idx=pos+q.length;}" +
            "if(idx<txt.length)frag.appendChild(document.createTextNode(txt.substring(idx)));n.parentNode.replaceChild(frag,n);});" +
            "F.i=-1;var cur=F.list.length?F.go(1):0;return JSON.stringify([cur,F.list.length]);})()"

    fun step(forward: Boolean): String =
        "(function(){" + CORE + "var c=F.go(${if (forward) 1 else -1});return JSON.stringify([c,F.list.length]);})()"

    fun clear(): String = "(function(){" + CORE + "F.clear();return '[0,0]';})()"

    /** "3/12" from the script's JSON reply, or "" when there is nothing to show. */
    fun summary(result: String?): String = runCatching {
        val raw = result?.trim()?.removeSurrounding("\"")?.replace("\\\"", "\"") ?: return ""
        val arr = org.json.JSONArray(raw)
        val total = arr.getInt(1)
        if (total == 0) "0" else "${arr.getInt(0)}/$total"
    }.getOrDefault("")
}
