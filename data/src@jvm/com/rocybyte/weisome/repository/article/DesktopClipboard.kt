package com.rocybyte.weisome.repository.article

import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException

/** Writes HTML to the desktop clipboard as both rich text and a plain-text fallback. */
internal fun writeDesktopHtml(html: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(HtmlTransferable(html), null)
}

private class HtmlTransferable(private val html: String) : Transferable {
    private val htmlFlavor = DataFlavor("text/html;class=java.lang.String")
    private val flavors = arrayOf(htmlFlavor, DataFlavor.stringFlavor)

    /** Returns defensive copies of the HTML and plain-text clipboard flavors. */
    override fun getTransferDataFlavors(): Array<DataFlavor> = flavors.copyOf()

    /** Reports whether this transferable can provide the requested clipboard flavor. */
    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor in flavors

    /** Returns clipboard content for a supported flavor and rejects unknown flavors. */
    override fun getTransferData(flavor: DataFlavor): Any =
        if (flavor in flavors) html else throw UnsupportedFlavorException(flavor)
}
