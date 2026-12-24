package events.boudicca.eventcollector

import base.boudicca.api.eventcollector.EventCollector
import events.boudicca.eventcollector.collectors.AlpenvereinCollector
import events.boudicca.eventcollector.collectors.AlpenvereinWienCollector
import events.boudicca.eventcollector.collectors.AntonBrucknerUniversitaetLinzCollector
import events.boudicca.eventcollector.collectors.ArenaNovaCollector
import events.boudicca.eventcollector.collectors.ArenaWienCollector
import events.boudicca.eventcollector.collectors.BrucknerhausCollector
import events.boudicca.eventcollector.collectors.BurgClamCollector
import events.boudicca.eventcollector.collectors.CCCEventsCollector
import events.boudicca.eventcollector.collectors.CafeTraxlmayrCollector
import events.boudicca.eventcollector.collectors.ChelseaClubCollector
import events.boudicca.eventcollector.collectors.ChelseaCollector
import events.boudicca.eventcollector.collectors.ClerieDeChaosEventsCollector
import events.boudicca.eventcollector.collectors.CoderDojoLinzCollector
import events.boudicca.eventcollector.collectors.DesignCenterLinzCollector
import events.boudicca.eventcollector.collectors.DevLolCollector
import events.boudicca.eventcollector.collectors.EnnsEventsCollector
import events.boudicca.eventcollector.collectors.ExplosivCollector
import events.boudicca.eventcollector.collectors.FamilienkarteEventCollector
import events.boudicca.eventcollector.collectors.FemaleCoderCollector
import events.boudicca.eventcollector.collectors.FhLugCollector
import events.boudicca.eventcollector.collectors.FlexCollector
import events.boudicca.eventcollector.collectors.FlohmarktCollector
import events.boudicca.eventcollector.collectors.FokusMenschCollector
import events.boudicca.eventcollector.collectors.FraeuleinFlorentineCollector
import events.boudicca.eventcollector.collectors.FuerUnsCollector
import events.boudicca.eventcollector.collectors.GrelleForelleCollector
import events.boudicca.eventcollector.collectors.JazzpointCollector
import events.boudicca.eventcollector.collectors.JkuEventCollector
import events.boudicca.eventcollector.collectors.KapuCollector
import events.boudicca.eventcollector.collectors.KunstuniversitaetLinzCollector
import events.boudicca.eventcollector.collectors.KupfTicketCollector
import events.boudicca.eventcollector.collectors.LandestheaterLinzCollector
import events.boudicca.eventcollector.collectors.LastSpaceCollector
import events.boudicca.eventcollector.collectors.LinzTermineCollector
import events.boudicca.eventcollector.collectors.LinzTourismusCollector
import events.boudicca.eventcollector.collectors.MaestroCollector
import events.boudicca.eventcollector.collectors.MetalCornerCollector
import events.boudicca.eventcollector.collectors.MuseumArbeitsweltCollector
import events.boudicca.eventcollector.collectors.MusiksommerBadSchallerbachCollector
import events.boudicca.eventcollector.collectors.OKHVoecklabruckCollector
import events.boudicca.eventcollector.collectors.OOESeniorenbundCollector
import events.boudicca.eventcollector.collectors.OehJkuCollector
import events.boudicca.eventcollector.collectors.OffinneCollector
import events.boudicca.eventcollector.collectors.OteloLinzCollector
import events.boudicca.eventcollector.collectors.OttakringerCollector
import events.boudicca.eventcollector.collectors.ParlamentCollector
import events.boudicca.eventcollector.collectors.PlanetTTCollector
import events.boudicca.eventcollector.collectors.PorgyAndBessCollector
import events.boudicca.eventcollector.collectors.PosthofCollector
import events.boudicca.eventcollector.collectors.RoedaCollector
import events.boudicca.eventcollector.collectors.RosengartenCollector
import events.boudicca.eventcollector.collectors.SandnerGaertnereiCollector
import events.boudicca.eventcollector.collectors.SchlachthofCollector
import events.boudicca.eventcollector.collectors.SpinnereiCollector
import events.boudicca.eventcollector.collectors.StadthalleWienCollector
import events.boudicca.eventcollector.collectors.StadtwerkstattCollector
import events.boudicca.eventcollector.collectors.StiftskonzerteCollector
import events.boudicca.eventcollector.collectors.SuedwindCollector
import events.boudicca.eventcollector.collectors.Szene1Collector
import events.boudicca.eventcollector.collectors.TabakfabrikLinzCollector
import events.boudicca.eventcollector.collectors.TechnologiePlauscherlCollector
import events.boudicca.eventcollector.collectors.TheaterInDerInnenstadtCollector
import events.boudicca.eventcollector.collectors.TheatherPhoenixCollector
import events.boudicca.eventcollector.collectors.TribueneLinzCollector
import events.boudicca.eventcollector.collectors.ValentinumCollector
import events.boudicca.eventcollector.collectors.ValugCollector
import events.boudicca.eventcollector.collectors.ViperRoomCollector
import events.boudicca.eventcollector.collectors.WeLocallyCollector
import events.boudicca.eventcollector.collectors.WissensturmCollector
import events.boudicca.eventcollector.collectors.WukCollector
import events.boudicca.eventcollector.collectors.ZeroxACollector
import events.boudicca.eventcollector.collectors.ZuckerfabrikCollector

/**
 * creates all of our eventcollectors, including the ones which are annotated with @Broken. those will be ignored by the EventCollectorCoordinatorBuilder
 */
@Suppress("LongMethod")
fun createEventCollectors(): List<EventCollector> =
    listOf(
        LinzTermineCollector(),
        PosthofCollector(),
        JkuEventCollector(),
        TechnologiePlauscherlCollector(),
        ZuckerfabrikCollector(),
        PlanetTTCollector(),
        BrucknerhausCollector(),
        OOESeniorenbundCollector(),
        KupfTicketCollector(),
        SpinnereiCollector(),
        SchlachthofCollector(),
        WissensturmCollector(),
        LandestheaterLinzCollector(),
        KapuCollector(),
        StadtwerkstattCollector(),
        OteloLinzCollector(),
        EnnsEventsCollector(),
        FuerUnsCollector(),
        StiftskonzerteCollector(),
        OehJkuCollector(),
        ArenaWienCollector(),
        ViperRoomCollector(),
        CafeTraxlmayrCollector(),
        BurgClamCollector(),
        StadthalleWienCollector(),
        MuseumArbeitsweltCollector(),
        OKHVoecklabruckCollector(),
        ValugCollector(),
        AlpenvereinCollector(),
        MetalCornerCollector(),
        FemaleCoderCollector(),
        FhLugCollector(),
        ZeroxACollector(),
        CCCEventsCollector(),
        ClerieDeChaosEventsCollector(),
        FamilienkarteEventCollector(),
        KunstuniversitaetLinzCollector(),
        AntonBrucknerUniversitaetLinzCollector(),
        TheatherPhoenixCollector(),
        RoedaCollector(),
        ParlamentCollector(),
        FlohmarktCollector(),
        FraeuleinFlorentineCollector(),
        ChelseaCollector(),
        LastSpaceCollector(),
        TheaterInDerInnenstadtCollector(),
        TabakfabrikLinzCollector(),
        FokusMenschCollector(),
        AlpenvereinWienCollector(),
        ArenaNovaCollector(),
        ChelseaClubCollector(),
        CoderDojoLinzCollector(),
        DesignCenterLinzCollector(),
        DevLolCollector(),
        ExplosivCollector(),
        FlexCollector(),
        GrelleForelleCollector(),
        JazzpointCollector(),
        LinzTourismusCollector(),
        MaestroCollector(),
        MusiksommerBadSchallerbachCollector(),
        OffinneCollector(),
        OttakringerCollector(),
        PorgyAndBessCollector(),
        RosengartenCollector(),
        SandnerGaertnereiCollector(),
        SuedwindCollector(),
        Szene1Collector(),
        TribueneLinzCollector(),
        ValentinumCollector(),
        WeLocallyCollector(),
        WukCollector(),
    )

/**
 * some servers do not send their complete certificate chain. this allows java to download the missing intermediate certificates, like browsers do.
 * this does not weaken the certificate check, the downloaded certificates still have to be signed by a trusted CA.
 * has to be called before the first https request
 */
fun enableDownloadOfMissingIntermediateCertificates() {
    System.setProperty("com.sun.security.enableAIAcaIssuers", "true")
    System.setProperty("com.sun.security.allowedAIALocations", ALLOWED_CERTIFICATE_LOCATIONS.joinToString(" "))
}

private val ALLOWED_CERTIFICATE_LOCATIONS =
    listOf(
        "http://secure.globalsign.com/cacert/", // needed for musiksommerbadschallerbach.at
    )
