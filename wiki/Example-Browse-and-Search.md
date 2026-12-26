# Browse & Search

## Popular & Latest

```kotlin
val popularPage = ext.getPopular(page = 1)
val latestPage = ext.getLatest(page = 1)
```

## Simple Title Search

```kotlin
val results = ext.search("shadow slave", page = 1)
```

## Multi-Filter Search

```kotlin
val filters = ext.catalogSource?.getFilters().orEmpty()
filters.filterIsInstance<Filter.Title>().firstOrNull()?.value = "dragon"
val filteredResults = ext.search(filters, page = 1)
```
