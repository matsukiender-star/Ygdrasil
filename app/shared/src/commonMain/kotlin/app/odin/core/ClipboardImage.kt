package app.odin.core

/** Lee una imagen del portapapeles del sistema como PNG, o null si no hay imagen o no se soporta. */
expect fun readClipboardImagePng(): ByteArray?
