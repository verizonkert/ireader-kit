# Quick Start

```kotlin
val kit = IReaderKit(context)

// 1. Fetch extension catalog
val catalog = kit.fetchCatalog()

// 2. Download & load an extension
val ext = kit.loadExtension(catalog.first())

// 3. Browse popular novels
val popular = ext.getPopular(page = 1)
val novel = popular.mangas.first()

// 4. Fetch chapters and read text
val chapters = ext.getChapterList(novel)
val text = ext.getChapterText(chapters.first())
```
