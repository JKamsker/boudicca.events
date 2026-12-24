package events.boudicca.enricher.service

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import base.boudicca.SemanticKeys
import base.boudicca.model.structured.dsl.structuredEvent
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.OffsetDateTime

class CityEnricherTest {
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "Emotion Apotheke Einsteinstraße 3 4020 Linz | Linz",
            "Stiftstraße 3a, 4490 St. Florian | St. Florian",
            "Hauptplatz 1, A-4910 Ried im Innkreis, Austria | Ried im Innkreis",
            "Schönngasse 15-17, 1020 Wien 2 | Wien",
            "4820 Bad Ischl (Eingang hinten) | Bad Ischl",
            "Hauptplatz 1, 4020 Linz Österreich | Linz",
            "Hausnummer 1234 Straße, 4400 Steyr | Steyr",
        ],
    )
    fun shouldFindCityInAddress(
        address: String,
        expectedCity: String,
    ) {
        assertThat(enrich(address = address)).isEqualTo(expectedCity)
    }

    @Test
    fun shouldStopAtEndOfLine() {
        assertThat(enrich(address = "Hauptplatz 1\n4020 Linz\nEingang im Hof")).isEqualTo("Linz")
    }

    @Test
    fun shouldFindCityInLocationName() {
        assertThat(enrich(name = "Emotion Apotheke Einsteinstraße 3 4020 Linz")).isEqualTo("Linz")
    }

    @Test
    fun shouldPreferAddressOverName() {
        assertThat(enrich(name = "Foo, 1010 Wien", address = "4020 Linz")).isEqualTo("Linz")
    }

    @Test
    fun shouldNotOverwriteCity() {
        assertThat(enrich(address = "4020 Linz", city = "Leonding")).isEqualTo("Leonding")
    }

    @ParameterizedTest
    @CsvSource("Hofgasse 19", "Straße 4020", "80331 München", "Halle 2027", "Hausnummer 1234 Straße")
    fun shouldIgnoreAddressesWithoutAustrianPostalCodeAndCity(address: String) {
        assertThat(enrich(address = address)).isNull()
    }

    private fun enrich(
        name: String? = null,
        address: String? = null,
        city: String? = null,
    ): String? {
        val event =
            structuredEvent("name", OffsetDateTime.now()) {
                withProperty(SemanticKeys.LOCATION_NAME_PROPERTY, name)
                withProperty(SemanticKeys.LOCATION_ADDRESS_PROPERTY, address)
                withProperty(SemanticKeys.LOCATION_CITY_PROPERTY, city)
            }
        return CityEnricher()
            .enrich(event)
            .getProperty(SemanticKeys.LOCATION_CITY_PROPERTY)
            .firstOrNull()
            ?.second
    }
}
