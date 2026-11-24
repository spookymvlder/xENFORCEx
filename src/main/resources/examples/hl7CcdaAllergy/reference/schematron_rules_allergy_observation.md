# Allergies section templates — real Schematron rules

This is **not** a copy of HL7's Schematron file. The real file (one combined Schematron covering
every C-CDA template, ~1MB, 432 `<sch:pattern>` blocks) carries only a liability disclaimer in its own
header, with no explicit redistribution grant the way [the XSD excerpt](xsd_excerpt_POCD_MT000040_Observation.xsd)'s
source file does — so rather than copying its English rule descriptions verbatim, this file restates
each rule in its own words. What's reproduced exactly is the functional substance: the real XPath
`test` expressions, element/attribute names, template and value-set OIDs, and `CONF` identifiers,
all verifiable against the source. **To read HL7's own original wording, see the source below.**

- Source: [HL7/CDA-ccda-2.1](https://github.com/HL7/CDA-ccda-2.1), `validation/Consolidated CDA
  Templates for Clinical Notes (US Realm) DSTU R2.1.sch`

This fixture's CSV schema models the whole Allergies section - the section wrapper itself plus all four
entry-level templates chained inside it - so all five real patterns are covered below, not just the
entry-level four:

| Template | Pattern | Root OID | Extension |
|---|---|---|---|
| Allergies and Adverse Reactions Section (entries required) (V3) | `p-urn-hl7ii-2.16.840.1.113883.10.20.22.2.6.1-2015-08-01-errors` | `2.16.840.1.113883.10.20.22.2.6.1` | `2015-08-01` |
| Allergy Concern Act | `p-urn-hl7ii-2.16.840.1.113883.10.20.22.4.30-2015-08-01-errors` | `2.16.840.1.113883.10.20.22.4.30` | `2015-08-01` |
| Allergy - Intolerance Observation (V2) | `p-urn-hl7ii-2.16.840.1.113883.10.20.22.4.7-2014-06-09-errors` | `2.16.840.1.113883.10.20.22.4.7` | `2014-06-09` |
| Reaction Observation | `p-urn-hl7ii-2.16.840.1.113883.10.20.22.4.9-2014-06-09-errors` | `2.16.840.1.113883.10.20.22.4.9` | `2014-06-09` |
| Severity Observation | `p-urn-hl7ii-2.16.840.1.113883.10.20.22.4.8-2014-06-09-errors` | `2.16.840.1.113883.10.20.22.4.8` | `2014-06-09` |

Each pattern's rules are what the real `<section>`/`<act>`/`<observation>` element must satisfy to
conform to that template — i.e. everything the [generic XSD type](xsd_excerpt_POCD_MT000040_Observation.xsd)
(`Act` for the Concern Act, `Observation` for the other three; the section-level XSD type isn't excerpted
there) leaves optional or unconstrained, that the Schematron pins down instead. Each pattern below is
also split into an `-errors-abstract` rule (the substantive asserts, reused by other templates that
extend this one) and the concrete rule that adds the `templateId` check itself — restated together here
as one table per template.

## Allergies and Adverse Reactions Section (entries required) (V3)

Template `2.16.840.1.113883.10.20.22.2.6.1`, extension `2015-08-01`. This is the section-level wrapper
this fixture is anchored at (`fieldId 0`) — not one of the four entry-level templates above, the
container they all chain inside. Extends a more general base pattern (`2.16.840.1.113883.10.20.22.2.6`,
same extension - the "entries optional" variant of this same section) via `sch:extends`, same pattern
as Allergy - Intolerance Observation extending Problem Observation.

| CONF | Rule (restated) | Real XPath `test` |
|---|---|---|
| 1198-7800 / 10378 / 32544 (base pattern) | Exactly one `templateId` with `root` = `2.16.840.1.113883.10.20.22.2.6` and `extension` = `2015-08-01` | `count(cda:templateId[@root='2.16.840.1.113883.10.20.22.2.6'][@extension='2015-08-01'])=1` |
| 1198-7527 / 10379 / 32545 | Exactly one `templateId` with `root` = `2.16.840.1.113883.10.20.22.2.6.1` and `extension` = `2015-08-01` | `count(cda:templateId[@root='2.16.840.1.113883.10.20.22.2.6.1'][@extension='2015-08-01'])=1` |
| 1198-15345 (base) / 15349 | Exactly one `code` element | `count(cda:code)=1` |
| 1198-15346 (base) / 15350 | That `code`'s own `@code` must equal `48765-2` (Allergies, adverse reactions, alerts) | `cda:code[@code='48765-2']` |
| 1198-7802 (base) / 7534 | Exactly one `title` | `count(cda:title)=1` |
| 1198-7803 (base) / 7530 | Exactly one `text` | `count(cda:text)=1` |
| 1198-7531 / 15446 | If no `nullFlavor` on the section itself: at least one `entry`, such that it contains exactly one Allergy Concern Act (V3) | `((count(@nullFlavor)=1) or (count(cda:entry[count(cda:act[cda:templateId[@root='2.16.840.1.113883.10.20.22.4.30'][@extension='2015-08-01']])=1]) > 0)) and (not((count(@nullFlavor)=1) and (count(cda:entry) > 0)))` |

Warnings-tier (both patterns combined): CONF 1198-7804/15444 - `SHOULD` contain zero or more `entry`
elements each wrapping an Allergy Concern Act - superseded at the "entries required" level by the SHALL
above, same overriding relationship as Reaction Observation's own SHALL rules over Problem Observation's
SHOULD ones.

### How this maps

`fieldId 1` = `code` (fixed `48765-2`, matches CONF 1198-15345/15346/15349/15350 exactly) and `fieldId 2`
= `title` (CONF 1198-7802/7534) are both modeled. `fieldId 3` = `entry` (`fieldRepeated=T`,
`minOccurs=2`/`maxOccurs=2`) is a real, legitimate instance of CONF 1198-7531's "at least one" - this
fixture's actual document always has exactly two, which is why `minOccurs`/`maxOccurs` were narrowed to
2 specifically rather than left open-ended, the same kind of narrowing-to-what's-actually-used already
applied to the dynamic coded values elsewhere in this fixture. `templateId` (CONF 1198-7800/7527, base
and entries-required) isn't modeled, consistent with every other `templateId` in this fixture. `text`
(CONF 1198-7803/7530) isn't modeled either - deliberately trimmed along with the human-readable table it
would hold (see the file header comment in `../condensedHl7AllergiesSection.xml` and the main
`../README.md`). The `nullFlavor`-on-the-section-itself branch of CONF 1198-7531 (a section can skip
`entry` entirely if it carries its own `nullFlavor`) isn't modeled - this fixture's own section is never
null, so this branch is never exercised either way.

## Allergy Concern Act

Template `2.16.840.1.113883.10.20.22.4.30`, extension `2015-08-01`. The wrapping `<act>` for an
allergy entry — contains the Allergy - Intolerance Observation below via a `SUBJ` `entryRelationship`.

| CONF | Rule (restated) | Real XPath `test` |
|---|---|---|
| 1198-7469 | `classCode` must equal `ACT` | `@classCode='ACT'` |
| 1198-7470 | `moodCode` must equal `EVN` | `@moodCode='EVN'` |
| 1198-7471 | Exactly one `templateId` with `root` = `2.16.840.1.113883.10.20.22.4.30` and `extension` = `2015-08-01` | `count(cda:templateId[@root='2.16.840.1.113883.10.20.22.4.30'][@extension='2015-08-01'])=1` |
| 1198-7472 | At least one `id` | `count(cda:id) > 0` |
| 1198-7477 | Exactly one `code` element | `count(cda:code)=1` |
| 1198-19158 | That `code`'s own `@code` must equal `CONC` | `cda:code[@code='CONC']` |
| 1198-7485 | Exactly one `statusCode` | `count(cda:statusCode)=1` |
| 1198-19086 | That `statusCode`'s `@code` must come from the **dynamic** value set `ProblemAct statusCode` (`urn:oid:2.16.840.1.113883.11.20.9.19`) | `cda:statusCode[@code and @code=document('voc.xml')/voc:systems/voc:system[@valueSetOid='2.16.840.1.113883.11.20.9.19']/voc:code/@value]` |
| 1198-7498 | Exactly one `effectiveTime` | `count(cda:effectiveTime)=1` |
| 1198-7504 | If `statusCode/@code='active'`, `effectiveTime` must have a `low` | `((../cda:statusCode[@code='active']) and (cda:low)) or not(../cda:statusCode[@code='active'])` |
| 1198-10085 | If `statusCode/@code='completed'`, `effectiveTime` must have a `high` | `count(cda:statusCode[@code='completed'])=0 or (count(cda:statusCode[@code='completed'])=1 and count(cda:effectiveTime[cda:high])=1)` |
| 1198-7509 / 1198-14925 / 1198-7915 | At least one `entryRelationship` with `@typeCode="SUBJ"` containing exactly one Allergy - Intolerance Observation (template `2.16.840.1.113883.10.20.22.4.7`/`2014-06-09`) | `count(cda:entryRelationship[@typeCode='SUBJ'][count(cda:observation[cda:templateId[@root='2.16.840.1.113883.10.20.22.4.7' and @extension='2014-06-09']])=1]) > 0` |

## Allergy - Intolerance Observation (V2)

Template `2.16.840.1.113883.10.20.22.4.7`, extension `2014-06-09`.

| CONF | Rule (restated) | Real XPath `test` |
|---|---|---|
| 1098-7379 | `classCode` must equal `OBS` | `@classCode='OBS'` |
| 1098-7380 | `moodCode` must equal `EVN` | `@moodCode='EVN'` |
| 1098-7381 | Exactly one `templateId` with `root` = `2.16.840.1.113883.10.20.22.4.7` and `extension` = `2014-06-09` | `count(cda:templateId[@root='2.16.840.1.113883.10.20.22.4.7'][@extension='2014-06-09'])=1` |
| 1098-7382 | At least one `id` | `count(cda:id) > 0` |
| 1098-15947 | Exactly one `code` element | `count(cda:code)=1` |
| 1098-15948 | That `code`'s own `@code` must equal `ASSERTION` | `cda:code[@code='ASSERTION']` |
| 1098-32153 | That `code`'s `@codeSystem` must equal `2.16.840.1.113883.5.4` (HL7 ActCode) | `cda:code[@codeSystem='2.16.840.1.113883.5.4']` |
| 1098-19084 | Exactly one `statusCode` | `count(cda:statusCode)=1` |
| 1098-19085 | That `statusCode`'s `@code` must equal `completed` | `cda:statusCode[@code='completed']` |
| 1098-7387 | Exactly one `effectiveTime` | `count(cda:effectiveTime)=1` |
| 1098-31538 | That `effectiveTime` must have exactly one `low` | `cda:effectiveTime[count(cda:low)=1]` |
| 1098-7390 | Exactly one `value` with `xsi:type="CD"`, whose code must come from the dynamic value set **Allergy and Intolerance Type** (`urn:oid:2.16.840.1.113883.3.88.12.3221.6.2`) | `count(cda:value[@xsi:type='CD'])=1` |
| 1098-7402 … 1098-7419 (one combined assertion) | Exactly one `participant` with `@typeCode="CSM"`, containing exactly one `participantRole` with `@classCode="MANU"`, containing exactly one `playingEntity` with `@classCode="MMAT"`, containing exactly one `code` whose value must come from the dynamic value set **Substance Reactant for Intolerance** (`urn:oid:2.16.840.1.113762.1.4.1010.1`) | `count(cda:participant[@typeCode='CSM'][count(cda:participantRole[@classCode='MANU'][count(cda:playingEntity[@classCode='MMAT'][count(cda:code)=1])=1])=1])=1` |

Two further rules in the same pattern apply only to a branch of this template used for a *negated*
finding (`inversionInd="true"` on a nested `SUBJ` `entryRelationship`) — out of scope for this example,
since the allergy entries used here (`../condensedHl7AllergiesSection.xml`) aren't negated findings.

## Reaction Observation

Template `2.16.840.1.113883.10.20.22.4.9`, extension `2014-06-09`. Nested inside the Allergy -
Intolerance Observation above via a `MFST` `entryRelationship`.

| CONF | Rule (restated) | Real XPath `test` |
|---|---|---|
| 1098-7325 | `classCode` must equal `OBS` | `@classCode='OBS'` |
| 1098-7326 | `moodCode` must equal `EVN` | `@moodCode='EVN'` |
| 1098-7323 | Exactly one `templateId` with `root` = `2.16.840.1.113883.10.20.22.4.9` and `extension` = `2014-06-09` | `count(cda:templateId[@root='2.16.840.1.113883.10.20.22.4.9'][@extension='2014-06-09'])=1` |
| 1098-7329 | At least one `id` | `count(cda:id) > 0` |
| 1098-16851 | Exactly one `code` element | `count(cda:code)=1` |
| 1098-31124 | That `code`'s own `@code` must equal `ASSERTION` | `cda:code[@code='ASSERTION']` |
| 1098-7328 | Exactly one `statusCode` | `count(cda:statusCode)=1` |
| 1098-19114 | That `statusCode`'s `@code` must equal `completed` | `cda:statusCode[@code='completed']` |
| 1098-7335 | Exactly one `value` with `xsi:type="CD"`, whose code must come from the dynamic value set **Problem** (`urn:oid:2.16.840.1.113883.3.88.12.3221.7.4`) | `count(cda:value[@xsi:type='CD'])=1` |

## Severity Observation

Template `2.16.840.1.113883.10.20.22.4.8`, extension `2014-06-09`. Nested inside the Reaction
Observation above via a `SUBJ` `entryRelationship`.

| CONF | Rule (restated) | Real XPath `test` |
|---|---|---|
| 1098-7345 | `classCode` must equal `OBS` | `@classCode='OBS'` |
| 1098-7346 | `moodCode` must equal `EVN` | `@moodCode='EVN'` |
| 1098-7347 | Exactly one `templateId` with `root` = `2.16.840.1.113883.10.20.22.4.8` and `extension` = `2014-06-09` | `count(cda:templateId[@root='2.16.840.1.113883.10.20.22.4.8'][@extension='2014-06-09'])=1` |
| 1098-19168 | Exactly one `code` element | `count(cda:code)=1` |
| 1098-19169 | That `code`'s own `@code` must equal `SEV` | `cda:code[@code='SEV']` |
| 1098-7352 | Exactly one `statusCode` | `count(cda:statusCode)=1` |
| 1098-19115 | That `statusCode`'s `@code` must equal `completed` | `cda:statusCode[@code='completed']` |
| 1098-7356 | Exactly one `value` with `xsi:type="CD"`, whose code must come from the dynamic value set **Severity** (`urn:oid:2.16.840.1.113883.3.88.12.3221.6.8`) | `count(cda:value[@xsi:type='CD'])=1` |

Note this pattern has no `id` requirement at all, unlike every other template here — not an omission,
that's genuinely what the real pattern asserts.

## How this maps to the project's CSV schema

[`../field_property_template_hl7_allergies_section.csv`](../field_property_template_hl7_allergies_section.csv)
reproduces most of the rules above directly, across all four templates. The recurring shape:
`classCode`/`moodCode` and (where present) `code`/`codeSystem` are each modeled as a `COMPOSITE` element
with two `CONSTITUENT` attribute fields (fixed-value `ENUMERATION` on each), rather than one row per
attribute. `statusCode` stays a plain `ENUMERATION` attribute (only one attribute worth checking) except
on the Allergy Concern Act, where the real rule binds it to a *dynamic* value set rather than a fixed
code — the CSV narrows it to the two values (`active`/`completed`) this fixture actually distinguishes
between, rather than the one value every other dynamic-value-set field below is narrowed to; see why
immediately below.

**Allergy Concern Act** (`fieldId 4` = `classCode`/`moodCode` composite, `7` = `id`, `8` = `code`
(single field - see the note on `code`/`codeSystem` pairs below the table), `11` = `statusCode`,
`12`/`13` = `effectiveTime`/`low`, `14` = the `SUBJ`
`entryRelationship` wrapping the observation below) covers CONF 1198-7469/7470/7472/7477/19158/7485/7498
directly. 1198-19086 (dynamic `ProblemAct statusCode` value set) is the fixed-vs-dynamic simplification
above. 1198-7504 (`low` conditionally required when `statusCode="active"`) **is** modeled as a real
conditional: `fieldId 13`'s `required` is `CR`, keyed off `fieldId 11` (`statusCode`) equaling `active` —
this is the one genuinely conditional-requirement rule demonstrated anywhere in this fixture, not a
flattened-to-unconditional stand-in. 1198-10085 (`high` conditionally required when `statusCode=
"completed"`) is **not** modeled, since this fixture has no `high` field under the Concern Act's
`effectiveTime` at all (only `low`) — adding one was out of scope for this change. 1198-7471
(`templateId`) isn't modeled (dropped with every `templateId` in this fixture — see `../README.md`).
1198-7509/14925/7915 (the `SUBJ` wrapper containing exactly one Allergy - Intolerance Observation) **is**
the real structure this CSV builds (`fieldId 14` → `15`).

**Allergy - Intolerance Observation** (`fieldId 15` = `classCode`/`moodCode` composite, `19` = `code`
(single field), `22` = `statusCode`, `23`/`24` = `effectiveTime`/`low`, `25` = `value` composite) covers
CONF 1098-7379/7380/7382*/15947/15948/32153/19084/19085/7387/31538 directly (*`id`, like `templateId`,
isn't modeled). The nested `participant`/`participantRole`/`playingEntity`/`code` structure (CONF
1098-7402…7419) is modeled as container fields down to `playingEntity`, with its own `code` a single
field too (`fieldId 31`).

**Reaction Observation** (`fieldId 37` = `classCode`/`moodCode` composite, `40` = `id`, `41` = `code`
(single field), `44` = `statusCode`, `45`-`47` = `effectiveTime`/`low`/`high`, `48` = `value` composite)
covers CONF 1098-7325/7326/7329/16851/31124/7328/19114 directly; 1098-7323 (`templateId`) isn't modeled.
CONF 1098-7447 (the whole Reaction Observation, i.e. `fieldId 34`'s own presence) and CONF 1098-7332
(`fieldId 45`'s own presence) are real `SHOULD`, not `SHALL`, rules - both now use `required=W` rather
than `R`, so a conformant entry that simply omits a reaction (or omits its `effectiveTime`) is no longer
wrongly rejected the way an unconditional `R` would reject it.

**Severity Observation** (`fieldId 54` = `classCode`/`moodCode` composite, `57` = `code` (single field),
`60` = `statusCode`, `61` = `value` composite) covers CONF 1098-7345/7346/19168/19169/7352/19115
directly; 1098-7347 (`templateId`) isn't modeled. This template genuinely has no `id` rule to skip (see
the note above the table).

**`code`/`codeSystem` pairs: single field, not `COMPOSITE`/`CONSTITUENT`.** `fieldId` 8, 19, 41, and 57
(the Concern Act's, Allergy-Intolerance Observation's, Reaction Observation's, and Severity
Observation's own `code`) are each one `ENUMERATION` field with `isAttribute=T`/`attributeName=code`,
not a `COMPOSITE` with a second `CONSTITUENT` independently re-reading `codeSystem`. The engine now
reads a sibling `codeSystem` attribute off the same node automatically whenever `codeSystemId` is
populated (see ImportSpec.txt's `codeSystemId` entry), so a field only needs its own row for that check
when `codeSystemId` is genuinely set - true for `fieldId 19` (CONF 1098-32153 really does fix
Allergy-Intolerance Observation's `codeSystem` to `2.16.840.1.113883.5.4`), but was never actually true
for 8, 41, or 57: none of Concern Act's, Reaction's, or Severity's own `errors-abstract` patterns assert
a `codeSystem` value for their `code` at all - that constraint was invented when this fixture was first
built, not reproduced from a real rule. Those three now leave `codeSystemId` blank, matching the real
rule set exactly instead of over-constraining it.

**CONF 1098-31538/16317** (Allergy-Intolerance's `effectiveTime` must contain exactly one `low`,
`fieldId 24`) and **CONF 1098-7333** (Reaction's `low`, `fieldId 46`) are now both `required=R`, not the
`RE` they were modeled as before nullFlavor support existed. The real document's second entry uses
`<low nullFlavor="UNK"/>` for both — a blank value, but a formally, legitimately null one, which `R`
with nullFlavor support correctly accepts (see NULLFLAVOR in `ImportSpec.txt`) while still rejecting a
`low` that's blank with no `nullFlavor` at all. `RE` previously accepted *any* blank value, nullFlavor
or not - a real-but-coarser constraint than what the document's own data actually demonstrates.

The four coded values each pattern binds to a dynamic external value set — allergy `value`'s code at
`fieldId 26`/SNOMED, `playingEntity/code`'s substance code at `fieldId 32`/RxNorm, reaction `value`'s
code at `fieldId 49`/SNOMED, severity `value`'s code at `fieldId 62`/SNOMED — are each the `CODED_VALUE`
constituent of their pair — exactly the gap `CODED_VALUE` was built to close, but only partially: SNOMED
CT and RxNorm are far too large to enumerate as a literal list in a CSV cell. The shipped schema instead
validates those four fields in open mode (identity + presence only; `fieldId 26`, `49`, `62`) or against
a schema-declared `codeSystemCode` constraint (`fieldId 32`), and documents (`../README.md`) how to opt
into real membership enforcement by importing an actual code list via the engine's "Code Systems" CLI
feature.
