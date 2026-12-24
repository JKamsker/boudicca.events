# Enricher

Enricher services can be called by EventCollectors to add additional data to events, a process we call "enrich".
This can be useful for allowing multiple EventCollectors to use common data or processing.

There can exist multiple Enricher services, and each of those can contain multiple actual Enrichers.
Currently, we have one Enricher service with multiple Enrichers as a simple SpringBoot app you can find [here](../../boudicca.base/enricher)

## Enricher API

This API offers a single endpoint for submitting a list of events and get a list of enriched events back. It is implemented as a Spring RestController you can find
it [here](../../boudicca.base/enricher/src/main/kotlin/base/boudicca/enricher/controller/EnricherController.kt)

## EnricherService

This service will call the actual Enrichers in the specified order and contains some error handling as well.
If the order of the actual Enrichers is important, for example if one depends on the other, use the SpringBoot `@Order` mechanism

## Enricher

Actual Enrichers implement the [Enricher](../../boudicca.base/enricher/src/main/kotlin/base/boudicca/enricher/service/Enricher.kt) interface and will be called by the
EnricherService.

Some guidelines to implementing Enrichers:

* preserve existing data
    * if an event already has some data set from the EventCollector the Enricher should preserve this data
* be nice to other servers
    * use the [Fetcher](EVENTCOLLECTORS.md#fetcher) for http requests, which takes care of delays and retries, and cache the results
    * return the event unchanged if the server does not work, an exception would fail the whole batch. The next collection will try it again

Current implementations are:

### CategoryEnricher

If no category is set this Enricher will try to look up the category via the type property of the event. Currently, this lookup is hardcoded via
the [EventCategory](../../boudicca.base/common-model/src/main/kotlin/base/boudicca/model/EventCategory.kt) enum

### RecurrenceEnricher

The recurrence enricher has a look at how often Events with the same name are collected and if they count more than 3 Events with the same name it will mark all of them as
recurring.
This surely can be made better.

### LocationEnricher

The LocationEnricher has a look at the `location.name` and `location.address` property of an Event and sees if it has additional data for that.
If some additional data is found it will apply all of them to the Event.

Currently, this additional data is maintained via a Google Sheet: https://docs.google.com/spreadsheets/d/1yYOE5gRR6gjNBim7hwEe3__fXoRAMtREkYbs-lsn7uM/edit#gid=1401733047 and is
updated every hour.
If you want to contribute to this data please contact us via our email or our discord server.

### CityEnricher

If an event has no `location.city` this enricher tries to find it in `location.address` or `location.name`, by looking for an Austrian postal code followed by a
name, for example "Einsteinstraße 3 4020 Linz". It runs after the LocationEnricher, which has better data.

### MusicBrainzArtistEnricher

This enricher looks at the name of an Event with category `MUSIC` and searches for known Artist names in there. If it finds them it will set the `concert.genre` and
`concert.bandlist` properties.
This enricher depends on the CategoryEnricher to run first.
The data is manually loaded from https://data.metabrainz.org/pub/musicbrainz/data/json-dumps/ and processed manually
via [MusicBrainzImporter.kt](../../boudicca.base/enricher-utils/src/main/kotlin/base/boudicca/enricher_utils/MusicBrainzImporter.kt)

## Broken Enrichers

If an Enricher does not work anymore see [Broken EventCollectors and Enrichers](BROKEN_SERVICES.md).

## AiService

The [AiService](../../boudicca.base/ai-lib/src/main/kotlin/base/boudicca/ai/AiService.kt) allows Enrichers and EventCollectors to use a large language model. It has no
function for custom prompts on purpose, if you need something new add another function with a predefined prompt to it.

* Currently there is only `parseDates`, which finds all dates in a text.
* It works with every provider which has an OpenAI-compatible API, including a local [Ollama](https://ollama.com/).
* The used tokens are logged per caller, and are available via `getTokenUsage()`.
* Results are cached if a redis server is configured.
* If you save a generated value please add `aiService.variants` to the key, see [AI Variants](../DATA_MODEL.md#ai-variants).

It is optional, so inject it as `ObjectProvider<AiService>` into your Enricher and use `getIfAvailable()`. For EventCollectors use the `AiServiceFactory`.

| Property                   | Description                                                                             |
|----------------------------|-----------------------------------------------------------------------------------------|
| `boudicca.ai.endpoint`     | base url of the API, for example `http://localhost:11434/v1`. Without it AI is disabled |
| `boudicca.ai.provider`     | name of the provider, for example `ollama`                                              |
| `boudicca.ai.model`        | name of the model, for example `llama3.1:8b`                                            |
| `boudicca.ai.apikey`       | API key, optional. Please set it via environment variable `BOUDICCA_AI_APIKEY`          |
| `boudicca.ai.cache.redis`  | url of a redis server for caching, for example `redis://localhost:6379`, optional       |
| `boudicca.ai.cache.days`   | how long results will be cached, default is 30                                          |
