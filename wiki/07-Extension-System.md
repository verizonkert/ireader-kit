# 07. Extension System

## Supported Extensions

`ireader-kit` supports native Android `.apk` extensions built with `io.github.ireaderorg:source-api` (such as those distributed by [IReaderorg/IReader-extensions](https://github.com/IReaderorg/IReader-extensions)).

- Extensions implementing `ireader.core.source.CatalogSource` support listings (popular/latest), filters, and search.
- Extensions implementing `ireader.core.source.Source` support novel details, chapter lists, and page/chapter content.
- Extensions implementing `ireader.core.source.DeepLinkSource` support URL matching and deep-link resolution.

## Unsupported Formats

- Kotlin/JS extension bundles (`js-sources` / JavaScriptCore) are not executed by `ExtensionLoader`; only Android DEX `.apk` extensions are supported.
