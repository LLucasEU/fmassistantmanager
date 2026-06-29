package com.fm.assman.services;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Convertit un nom de pays (en français, tel qu'exporté par FMRTE) en chemin
 * d'image locale depuis {@code /img/nations/}.
 */
public final class CountryFlags {

    private CountryFlags() {}

    private static final Map<String, String> IMAGE_PATHS = Map.ofEntries(
        // ── Îles Britanniques ────────────────────────────────────────────────────
        Map.entry("Angleterre",                    "europe/eng.png"),
        Map.entry("Écosse",                        "europe/sco.png"),
        Map.entry("Pays de Galles",                "europe/wal.png"),
        Map.entry("Irlande du Nord",               "europe/nir.png"),
        Map.entry("Irlande",                       "europe/irl.png"),
        Map.entry("Gibraltar",                     "europe/gib.png"),
        // ── Europe de l'Ouest ────────────────────────────────────────────────────
        Map.entry("France",                        "europe/fra.png"),
        Map.entry("Allemagne",                     "europe/ger.png"),
        Map.entry("Espagne",                       "europe/esp.png"),
        Map.entry("Portugal",                      "europe/por.png"),
        Map.entry("Italie",                        "europe/ita.png"),
        Map.entry("Pays-Bas",                      "europe/ned.png"),
        Map.entry("Belgique",                      "europe/bel.png"),
        Map.entry("Suisse",                        "europe/sui.png"),
        Map.entry("Autriche",                      "europe/aut.png"),
        Map.entry("Luxembourg",                    "europe/lux.png"),
        Map.entry("Pays Basque",                   "europe/bas.png"),
        // ── Europe du Nord ───────────────────────────────────────────────────────
        Map.entry("Danemark",                      "europe/den.png"),
        Map.entry("Suède",                         "europe/swe.png"),
        Map.entry("Norvège",                       "europe/nor.png"),
        Map.entry("Finlande",                      "europe/fin.png"),
        Map.entry("Islande",                       "europe/isl.png"),
        Map.entry("Îles Féroé",                    "europe/fro.png"),
        // ── Europe de l'Est & Balkans ────────────────────────────────────────────
        Map.entry("Pologne",                       "europe/pol.png"),
        Map.entry("République tchèque",            "europe/cze.png"),
        Map.entry("Slovaquie",                     "europe/svk.png"),
        Map.entry("Hongrie",                       "europe/hun.png"),
        Map.entry("Roumanie",                      "europe/rom.png"),
        Map.entry("Bulgarie",                      "europe/bul.png"),
        Map.entry("Ukraine",                       "europe/ukr.png"),
        Map.entry("Russie",                        "europe/rus.png"),
        Map.entry("Biélorussie",                   "europe/blr.png"),
        Map.entry("Moldavie",                      "europe/mda.png"),
        Map.entry("Croatie",                       "europe/cro.png"),
        Map.entry("Serbie",                        "europe/ser.png"),
        Map.entry("Slovénie",                      "europe/svn.png"),
        Map.entry("Bosnie-Herzégovine",            "europe/bih.png"),
        Map.entry("Monténégro",                    "europe/mgo.png"),
        Map.entry("Macédoine du Nord",             "europe/mkd.png"),
        Map.entry("Albanie",                       "europe/alb.png"),
        Map.entry("Kosovo",                        "europe/kos.png"),
        Map.entry("Grèce",                         "europe/gre.png"),
        Map.entry("Turquie",                       "europe/tur.png"),
        Map.entry("Chypre",                        "europe/cyp.png"),
        Map.entry("Estonie",                       "europe/est.png"),
        Map.entry("Lettonie",                      "europe/lva.png"),
        Map.entry("Lituanie",                      "europe/ltu.png"),
        Map.entry("Géorgie",                       "europe/geo.png"),
        Map.entry("Arménie",                       "europe/arm.png"),
        Map.entry("Azerbaïdjan",                   "europe/aze.png"),
        Map.entry("Kazakhstan",                    "europe/kaz.png"),
        Map.entry("Ouzbékistan",                   "asia/uzb.png"),
        Map.entry("Kirghizistan",                  "asia/kgz.png"),
        Map.entry("Tadjikistan",                   "asia/tjk.png"),
        Map.entry("Malte",                         "europe/mlt.png"),
        Map.entry("Israël",                        "europe/isr.png"),
        // ── Moyen-Orient ─────────────────────────────────────────────────────────
        Map.entry("Arabie Saoudite",               "asia/ksa.png"),
        Map.entry("Arabie saoudite",               "asia/ksa.png"),
        Map.entry("Iran",                          "asia/irn.png"),
        Map.entry("Qatar",                         "asia/qat.png"),
        Map.entry("Émirats arabes unis",           "asia/uae.png"),
        Map.entry("Jordanie",                      "asia/jor.png"),
        Map.entry("Liban",                         "asia/lib.png"),
        Map.entry("Irak",                          "asia/irq.png"),
        Map.entry("Syrie",                         "asia/syr.png"),
        Map.entry("Palestine",                     "asia/pal.png"),
        // ── Amérique du Sud ───────────────────────────────────────────────────────
        Map.entry("Brésil",                        "samerica/bra.png"),
        Map.entry("Argentine",                     "samerica/arg.png"),
        Map.entry("Colombie",                      "samerica/col.png"),
        Map.entry("Uruguay",                       "samerica/uru.png"),
        Map.entry("Chili",                         "samerica/chi.png"),
        Map.entry("Équateur",                      "samerica/ecu.png"),
        Map.entry("Pérou",                         "samerica/per.png"),
        Map.entry("Paraguay",                      "samerica/par.png"),
        Map.entry("Bolivie",                       "samerica/bol.png"),
        Map.entry("Venezuela",                     "samerica/ven.png"),
        Map.entry("Guyana",                        "namerica/guy.png"),
        Map.entry("Suriname",                      "namerica/sur.png"),
        Map.entry("Guyane",                        "namerica/guf.png"),
        // ── Amérique du Nord & Caraïbes ──────────────────────────────────────────
        Map.entry("Mexique",                       "namerica/mex.png"),
        Map.entry("États-Unis",                    "namerica/usa.png"),
        Map.entry("Canada",                        "namerica/can.png"),
        Map.entry("Jamaïque",                      "namerica/jam.png"),
        Map.entry("République dominicaine",        "namerica/dom.png"),
        Map.entry("Cuba",                          "namerica/cub.png"),
        Map.entry("Haïti",                         "namerica/hai.png"),
        Map.entry("Costa Rica",                    "namerica/crc.png"),
        Map.entry("Honduras",                      "namerica/hon.png"),
        Map.entry("Guatemala",                     "namerica/gua.png"),
        Map.entry("Panama",                        "namerica/pan.png"),
        Map.entry("Salvador",                      "namerica/slv.png"),
        Map.entry("Grenade",                       "namerica/grn.png"),
        Map.entry("Martinique",                    "namerica/mtq.png"),
        Map.entry("Guadeloupe",                    "namerica/glp.png"),
        Map.entry("Antigua-et-Barbuda",            "namerica/atg.png"),
        Map.entry("Barbade",                       "namerica/brb.png"),
        Map.entry("Trinité-et-Tobago",             "namerica/tri.png"),
        Map.entry("Sainte-Lucie",                  "namerica/lca.png"),
        Map.entry("Saint-Kitts et Névis",          "namerica/skn.png"),
        Map.entry("Dominique",                     "namerica/dma.png"),
        Map.entry("Curaçao",                       "namerica/cur.png"),
        Map.entry("Bermudes",                      "namerica/ber.png"),
        Map.entry("Îles Caïmans",                  "namerica/cay.png"),
        Map.entry("Anguilla",                      "namerica/aia.png"),
        Map.entry("îles Vierges",                  "namerica/vgb.png"),
        Map.entry("Montserrat",                    "namerica/msr.png"),
        // ── Afrique ──────────────────────────────────────────────────────────────
        Map.entry("Sénégal",                       "africa/sen.png"),
        Map.entry("Maroc",                         "africa/mar.png"),
        Map.entry("Algérie",                       "africa/alg.png"),
        Map.entry("Tunisie",                       "africa/tun.png"),
        Map.entry("Égypte",                        "africa/egy.png"),
        Map.entry("Nigeria",                       "africa/nga.png"),
        Map.entry("Ghana",                         "africa/gha.png"),
        Map.entry("Côte d'Ivoire",                 "africa/civ.png"),
        Map.entry("Cameroun",                      "africa/cmr.png"),
        Map.entry("Mali",                          "africa/mli.png"),
        Map.entry("Guinée",                        "africa/gui.png"),
        Map.entry("Guinée-Bissau",                 "africa/gnb.png"),
        Map.entry("Guinée Équatoriale",            "africa/eqg.png"),
        Map.entry("Burkina Faso",                  "africa/bfa.png"),
        Map.entry("Gabon",                         "africa/gab.png"),
        Map.entry("Congo",                         "africa/cgo.png"),
        Map.entry("République démocratique du Congo", "africa/cod.png"),
        Map.entry("Angola",                        "africa/ang.png"),
        Map.entry("Mozambique",                    "africa/moz.png"),
        Map.entry("Afrique du Sud",                "africa/rsa.png"),
        Map.entry("Zimbabwe",                      "africa/zim.png"),
        Map.entry("Zambie",                        "africa/zam.png"),
        Map.entry("Tanzanie",                      "africa/tan.png"),
        Map.entry("Ouganda",                       "africa/uga.png"),
        Map.entry("Kenya",                         "africa/ken.png"),
        Map.entry("Togo",                          "africa/tog.png"),
        Map.entry("Bénin",                         "africa/ben.png"),
        Map.entry("Îles du Cap-Vert",              "africa/cpv.png"),
        Map.entry("Comores",                       "africa/com.png"),
        Map.entry("Madagascar",                    "africa/mad.png"),
        Map.entry("Somalie",                       "africa/som.png"),
        Map.entry("Liberia",                       "africa/lbr.png"),
        Map.entry("Sierra Leone",                  "africa/sle.png"),
        Map.entry("Éthiopie",                      "africa/eth.png"),
        Map.entry("Érythrée",                      "africa/eri.png"),
        Map.entry("Namibie",                       "africa/nam.png"),
        Map.entry("Soudan du Sud",                 "africa/rsd.png"),
        Map.entry("Mauritanie",                    "africa/mtn.png"),
        Map.entry("Libye",                         "africa/lby.png"),
        Map.entry("République centrafricaine",     "africa/cta.png"),
        Map.entry("Gambie",                        "africa/gam.png"),
        // ── Asie & Océanie ───────────────────────────────────────────────────────
        Map.entry("Japon",                         "asia/jpn.png"),
        Map.entry("Corée du Sud",                  "asia/kor.png"),
        Map.entry("Chine",                         "asia/chn.png"),
        Map.entry("Hong Kong (RP de Chine)",       "asia/hkg.png"),
        Map.entry("Taipei chinois (RP de Chine)",  "asia/tpe.png"),
        Map.entry("Australie",                     "oceania/aus.png"),
        Map.entry("Nouvelle-Zélande",              "oceania/nzl.png"),
        Map.entry("Inde",                          "asia/ind.png"),
        Map.entry("Pakistan",                      "asia/pak.png"),
        Map.entry("Bangladesh",                    "asia/ban.png"),
        Map.entry("Sri Lanka",                     "asia/sri.png"),
        Map.entry("Indonésie",                     "asia/idn.png"),
        Map.entry("Vietnam",                       "asia/vie.png"),
        Map.entry("Thaïlande",                     "asia/tha.png"),
        Map.entry("Malaisie",                      "asia/mas.png"),
        Map.entry("Philippines",                   "asia/phi.png"),
        Map.entry("Singapour",                     "asia/sin.png"),
        Map.entry("Afghanistan",                   "asia/afg.png"),
        Map.entry("Papouasie-Nouvelle-Guinée",     "oceania/png.png"),
        Map.entry("Samoa",                         "oceania/sam.png"),
        Map.entry("Corée du Nord",                 "asia/prk.png"),
        Map.entry("Bahreïn",                       "asia/bhr.png"),
        Map.entry("Koweït",                        "asia/kuw.png"),
        Map.entry("Oman",                          "asia/oma.png"),
        Map.entry("Cambodge",                      "asia/cam.png"),
        Map.entry("Timor Oriental",                "asia/tmp.png"),
        Map.entry("Yémen",                         "asia/yem.png"),
        Map.entry("Népal",                         "asia/nep.png"),
        Map.entry("Nepal",                         "asia/nep.png"),
        Map.entry("Brunei",                        "asia/bru.png"),
        Map.entry("Sultanat de Brunei",            "asia/bru.png"),
        Map.entry("Turkménistan",                  "asia/tkm.png"),
        Map.entry("Îles Mariannes",                "oceania/nrm.png"),
        Map.entry("Birmanie",                      "asia/mya.png")
    );

    /**
     * Retourne les chemins d'image (relatifs à {@code /img/nations/}) pour les
     * nationalités données. Les pays non reconnus sont ignorés.
     *
     * @param nationalities nationalités séparées par une virgule (ex. "France, Maroc")
     * @return liste ordonnée de chemins (peut être vide)
     */
    public static List<String> toImagePaths(String nationalities) {
        if (nationalities == null || nationalities.isBlank()) return List.of();
        return Arrays.stream(nationalities.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(IMAGE_PATHS::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }
}
