package dev.eightsix.opencode.feature.session

import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.FsEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class FileIconsTest {
    @Test
    fun `maps common file types to material symbols`() {
        assertEquals(OcIcons.Folder, fileIcon(FsEntry("src/", "directory")))
        assertEquals(OcIcons.FolderOpen, fileIcon(FsEntry("src/", "directory"), expanded = true))
        assertEquals(OcIcons.Markdown, fileIcon(FsEntry("README.md")))
        assertEquals(OcIcons.Html, fileIcon(FsEntry("index.html")))
        assertEquals(OcIcons.Css, fileIcon(FsEntry("app.scss")))
        assertEquals(OcIcons.Javascript, fileIcon(FsEntry("Main.kt").copy(path = "main.ts")))
        assertEquals(OcIcons.Code, fileIcon(FsEntry("Main.kt")))
        assertEquals(OcIcons.Terminal, fileIcon(FsEntry("run.sh")))
        assertEquals(OcIcons.DataObject, fileIcon(FsEntry("config.json")))
        assertEquals(OcIcons.TableChart, fileIcon(FsEntry("data.csv")))
        assertEquals(OcIcons.Database, fileIcon(FsEntry("app.sqlite")))
        assertEquals(OcIcons.PictureAsPdf, fileIcon(FsEntry("doc.pdf")))
        assertEquals(OcIcons.Image, fileIcon(FsEntry("shot.png")))
        assertEquals(OcIcons.AudioFile, fileIcon(FsEntry("clip.mp3")))
        assertEquals(OcIcons.VideoFile, fileIcon(FsEntry("clip.mp4")))
        assertEquals(OcIcons.FolderZip, fileIcon(FsEntry("bundle.zip")))
        assertEquals(OcIcons.Docs, fileIcon(FsEntry("notes.docx")))
        assertEquals(OcIcons.TextSnippet, fileIcon(FsEntry("log.txt")))
        assertEquals(OcIcons.Settings, fileIcon(FsEntry("Dockerfile")))
        assertEquals(OcIcons.Lock, fileIcon(FsEntry("yarn.lock")))
        assertEquals(OcIcons.Description, fileIcon(FsEntry("unknown")))
    }
}
