# Roadmap

Durable, cross-session backlog for xml-auto-validator. Check items off as they land; append new
sub-items as they're discovered rather than guessing them in ahead of time. Within a single working
session, granular sub-steps for whichever phase is active are also tracked with Claude Code's
session-scoped task list — this file is the part that survives between sessions.

Phases are worked in order. Phase 5 is a placeholder, deliberately not scheduled yet.

## Phase 1 — Fix identified inconsistencies

From a full read-only audit of `ImportSpec.txt` against actual code behavior (2026-08-18/19). Each
item below is a spec-vs-behavior mismatch, verified by running the program against a modified CSV
fixture, not just inferred from reading code.

- [x] **`dataType` is documented as Required but silently unenforced.** No schema-side check exists
      for "dataType is required unless groupingType is CONTAINER/COMPOSITE/CONSTITUENT" — a blank
      `dataType` on an ordinary field just skips all type-specific validation forever, with zero
      signal to the author.
      **Decided:** default to `STRING` and log a `WARNING`, then continue. Implement in
      `FieldPropertyFactory.applyDefaults` (alongside the other blank-column defaults there) rather
      than as a schema-validator check, since it's a default, not a rejection. The warning should
      name the field and say a dataType was expected.

- [x] **Four columns crash the whole program instead of logging an error.** Verified directly: a
      typo in any of these produces an uncaught `IllegalArgumentException` with a raw stack trace,
      zero entries in the error log, and the run dies before any other field is checked.
      - `dataType` (e.g. `sting`) — `FieldDataType.valueOf`
      - `required` (e.g. `X`) — `Usage.valueOfAbbreviation` throws `IllegalArgumentException` directly
      - `groupingType` (e.g. `CONTAINR`) — `GroupingType.valueOf`
      - `condRequiredLogic` / `condRepeatedLogic` (e.g. `XOR`) — `LinkLogic.valueOf`
      Root cause: these four are parsed in `FieldPropertyFactory.parseRow`/`FieldPropertyConverter`,
      *after* OpenCSV's own binding step, so they miss the try/catch in `ReadCSV` that turns a bad
      `active`/`fieldRepeated`/`isAttribute`/`expireDate` value into a clean FATAL log entry (those
      go through custom `AbstractBeanField` converters, which OpenCSV wraps). Fix should make these
      four report through the same error-log pipeline — likely FATAL, matching the severity the spec
      already assigns to unrecoverable schema-shape problems — rather than throwing raw.

- [x] **`expireDate`'s documented format doesn't actually parse.** Spec says `yyyy-MM-dd`. Verified:
      that format throws a FATAL CSV parse error; `dd-MM-yyyy` is what's actually accepted. Cause:
      `CustomDateConverter`'s class-level default (`yyyy-MM-dd`) gets unconditionally overwritten by
      `ProcessingOverrides`'s constructor default (`dd-MM-yyyy`) via `ReadCSV`'s `setConverters()`
      call, and nothing ever calls `setDateFormat()` to change it. Decide which format is canonical —
      probably ISO, matching every other date-family type in the spec — and fix whichever side is
      wrong (likely `ProcessingOverrides`'s default). This will interact with Phase 2's config file,
      since date format is exactly the kind of thing that belongs there.

- [x] **`minLength`/`maxLength` apply to every dataType, not just strings.** Spec said "If string
      field...". Actual (was): `validateLength` ran unconditionally in `validateSimpleField` for any
      dataType, with no schema-side gate.
      **Decided:** scoped to STRING and CHARACTER for now. Implemented as `FieldDataType.
      supportsLength()` (switch-based, matching `TypedPredicateFactory.supportsRanges`'s existing
      style) rather than a boolean added to every enum constant's constructor call — extending the
      list later (EMAIL, URL, TELEPHONE, POSTAL_CODE, LABEL, COUNTRY_CODE are the natural next
      candidates) is a one-line edit to that single switch, read by both
      `SingleFieldPropertyValidator.validateLengthConstraints` (schema-side: reports an ERROR if set
      on an unsupported type, plus min<=max/min>=0 sanity) and `SingleFormFieldValidator` (document-
      side: skips the length check entirely for an unsupported type, rather than applying a
      meaningless one on top of the schema-level error).

- [x] **`regexPattern` schema-validity is checked late.** Was: not caught until a real document was
      validated (`SingleFormFieldValidator.validateRegex`'s `PatternSyntaxException` catch), unlike
      every other schema-shape problem (ranges, enumerations, cardinality), which is caught once at
      CSV import time.
      **Fixed:** added `SingleFieldPropertyValidator.validateRegexPattern`, which compiles the pattern
      at import and reports an ERROR if it doesn't. The document-side try/catch was deliberately kept
      as-is rather than removed: an ERROR doesn't halt the import, so a schema that still carries the
      bad pattern by the time a document is validated needs its own defense against the same
      exception, not just an earlier warning about it.

- [x] **"Required" labeling is overloaded across three different enforcement tiers**, which is what
      prompted this whole list.
      **Resolved with a rule, not new vocabulary:** rather than introducing tier labels into the doc,
      added a preamble sentence stating what Required/Optional actually mean for a blank cell -
      Required if blank is an error or produces a warned default (dataType), Optional if blank
      produces a silent, unremarkable default (`required` itself → O, `active` → true, `fieldRepeated`
      → F). Only one column's label was actually wrong under that rule: `required` (the column) was
      relabeled from Required to Optional. `fieldId`/`fieldName` (hard required) and `parentId`
      (contextually required, exempt for the anchor) already fit the rule as-is.
      **Bonus finding, fixed in the same pass:** `parentId`'s own text told authors to write the
      literal value `"root"` for the anchor field. Verified against the code: the only place `"root"`
      is checked as a special string is commented-out and dead; the actual anchor-detection logic is
      `parentId == null`, and the working fixtures already leave it blank, not `"root"`. Following the
      doc's own instruction literally would have broken import for that field (unresolvable parentId
      `"root"` -> FATAL). Fixed the wording to say "leave blank."

## Phase 2 — CLI settings menu and config file

Replaces `TEMPSETTINGS`'s hardcoded test values with a real, persistent-process CLI: a settings menu
backed by an importable/exportable config file, plus top-level modes for schema-only validation,
review (full pipeline, holds the result without committing), and a commit stub pending Phase 4's
output design.

Designed (2026-08-26):
- Config format: Java Properties (no new dependency; every setting is a flat scalar).
- Config keys (mapped from `ImportSettings`/`ProcessingOverrides`/`ErrorSettings`): `xmlFilePath`,
  `xsdFilePath`, `specFilePath`, `rootId`, `skipXsdValidation` (renamed from `testIgnoreXSD`),
  `dateFormat`, `errorThreshold`. Derived runtime state (`rootField`, `specImported`) is never
  persisted or menu-edited.
- `anchorElementName`/`anchorElementIndex` are excluded from the config and menu entirely — traced
  both to confirm: `anchorElementName` is auto-overwritten from the real anchor field right after CSV
  processing, before its only read site, so a human-supplied value is discarded before use; `TEMPSETTINGS`
  even hardcoded the wrong field name and nothing ever noticed, since it was never actually used.
  `anchorElementIndex` has exactly one read site and nothing anywhere gives meaning to a nonzero
  value. See the cleanup item below.
- `rootId` stays, confirmed genuinely necessary: it is not equivalent to "the anchor" (parentId ==
  null) — in the sample CSV, root (`application`) is a *child* of the anchor (`prospectiveDrivers`).
  It's the only mechanism to start real parsing past a wrapper level; nothing auto-derives it today.
- Settings menu: Cancel / Apply (runtime only) / Apply and save / Reload from file, modeled as three
  states (on-disk, active/runtime, working/in-progress-edit) so "only reload when manually triggered"
  falls out naturally rather than needing special-casing.
- Top-level menu: Edit settings / Validate schema only / Review / Commit pending form (stub) /
  Discard pending form / Review error logs (browses `ErrorSettings`' already-numbered in-session logs)
  / Exit. One pending reviewed form at a time; starting a new review while one is pending prompts to
  resolve it first.

Not yet scoped, tracked here rather than solved now:
- **Persist error logs to disk**, with an `errorLogDirectory` setting. Deliberately not added to the
  config/menu yet — a setting nothing reads or writes is the exact trap `anchorElementName` turned
  out to be. Append to one file per session vs. a new file per program start is TBD; if prior runs
  should be reloadable (not just archived), the current plain-text log format probably isn't enough
  and something structured (JSON is the leading candidate) is needed instead.
- **Find a default for `rootId`** for when it isn't set in config. Today, leaving it unset makes the
  "roots" list empty and produces a clean FATAL ("No field found that matches the fieldId set in
  Import Settings") rather than crashing, so this isn't urgent - it's about finding a friendlier
  default (if one exists) rather than fixing a broken state.
- **Remove `anchorElementName`/`anchorElementIndex` from `ImportSettings`/`ImportXml` entirely**,
  not just from the config/menu — the one real use (a DOM lookup for whitespace-stripping in
  `ImportXml.getDocument()`) can take `context.getAnchor()`'s fieldName directly and hardcode index
  `0` inline, with no settings object involved at all. Separate, smaller cleanup from adding the menu.

## Phase 3 — Review code system code

`FieldCodeSpec` (codeSystemName/Id/Version/Code) is built on every field and never read by anything
beyond storage. A second, unrelated, entirely unreferenced class `CodeSystem.java`
(`codeValues` list, `codeSystemPublisher`, `codeSystemDescription` — richer than `FieldCodeSpec`) is
never instantiated anywhere. Both look like early groundwork for the planned CODED_VALUE feature (see
memory: CODED_VALUE / CUSTOM plans). Decide what's actually needed, consolidate or remove the rest.

Designed and implemented (2026-11-21), surfaced while mapping a real HL7 C-CDA template to a CSV
schema for a validation poster: 11 of 13 real conformance rules mapped onto existing columns, but 2
needed a value bound to an external coded vocabulary (SNOMED CT) too large to enumerate inline.

- [x] **`dataType` CODED_VALUE implemented.** `codeSystemId` is now required when `dataType ==
      CODED_VALUE` — mirrors `enumeration` being required for `ENUMERATION`: without an identity,
      there's nothing to validate against, open or closed.
- [x] **`codeSystemCode` repurposed, not duplicated.** It was documented as "the field's code in the
      code system" but that meaning was never implemented. Rebuilt as its evident original intent: a
      comma-delimited list of the field's own literal/numeric-range (`start..end`, reusing
      `TypedPredicateFactory`)/prefix-wildcard (trailing `*`) code constraints, checked unconditionally
      whenever populated — no import required. Changed from a single `String` to `List<String>`
      (`FieldPropertyRow`, `ResolvedFieldPropertyRow`, `FieldCodeSpec`); see `CodeConstraintMatcher`.
- [x] **`codeSystemEnforceValues` added** (new column, defaults `F`) — opt-in membership checking
      against a bulk-imported Code System's code list, deliberately separate from `codeSystemCode`:
      most real external vocabularies are too large to enumerate in this CSV at all, so enforcement
      only happens when a schema author asks for it *and* a list has actually been imported. A
      Code System that's only a stub (identity known, no list yet) reports a `NOTIFICATION`, not an
      `ERROR`, when enforcement is requested against it — the field can still be fully valid by every
      check that *is* available.
- [x] **`CodeSystem.java` rebuilt** (identity + `List<CodeEntry>`, `CodeEntry` = code/displayName/
      active/expireDate — the field-property CSV's own retirement convention) and wired up via a new
      `CodeSystemRegistry` singleton (`settings` package), persisted as one JSON file per
      `codeSystemId` under a `codesystems/` directory (bare CWD-relative, matching
      `xenforcex.properties`'s own convention — this codebase has no app-data-directory mechanism).
      Reuses Gson, already a dependency via `JsonFormWriter`; no new dependency added.
- [x] **New CLI menu: "Code Systems"** (`CodeSystemMenu`) — view/edit identity/delete (with
      confirmation)/view code values for existing Code Systems; add a new one via identity
      (JSON import, with an offered blank-template save, or manual entry) then code values (CSV
      import — new `code`/`displayName`/`active`/`expireDate` columns, reusing `ReadCSV`'s existing
      `withBufferedReader`/`CsvToBeanBuilder` plumbing via a new, parallel `importCodeValuesCsv` — or
      manual entry, or skip and stay a stub). Editing individual codes in place is explicitly
      unsupported by design: changing a Code System's values always means re-importing the whole CSV.
- Deferred, not part of this pass: `CUSTOM` (still unimplemented), referencing a `CODED_VALUE` field
  as a condition-token source by code, and any database engine for Code System storage (flat JSON was
  judged sufficiently light).

**Discovered while building the `hl7CcdaAllergy` example (2026-11-22)**, verified by actually running
the engine, not inferred from reading code — three real, durable findings, not specific to
`CODED_VALUE`, worth recording here rather than rediscovering later. One ("multi-attribute elements")
turned out to be a fixable bug once pointed at the mechanism already meant for it, not a wall; two
remain real boundaries.

- [x] **Multi-attribute elements: `COMPOSITE`/`CONSTITUENT`, fixed, not worked around.** A schema row
      matches an element and reads exactly one of its attributes as that field's value; a second
      attribute on the same element (e.g. a `code` element's `code` *and* `codeSystem`) needs a second
      row. `groupingType=COMPOSITE` plus `CONSTITUENT` children was already built for exactly this -
      `FormParser.parseConstituentsFromNode` correctly reads every constituent's attribute off the
      same composite element - but two pieces were missing: `ValidateFormExtract`'s required/
      cardinality checks iterated constituents as if they were separate `FormField` tree children
      (which they never are), producing false "missing" errors, and `SingleFormFieldValidator`'s
      `CompositeField` branch was a `//TODO` no-op, so a wrong constituent value went unchecked.
      Fixed: `walkRequiredFields`/`walkCardinality` now skip constituents in the ordinary child-search
      loop and check presence/populated-ness against the composite's own data instead
      (`checkConstituentRequired`); `SingleFormFieldValidator.validateCompositeField` validates each
      constituent against its own `FieldProperty` (the same `validateValueAgainstProperty` a
      `SimpleField` uses); `ProcessFormExtract`'s `ENUMERATION` canonicalization pass now also walks a
      composite's constituents, not just `SimpleField`s. `hl7CcdaAllergy`'s schema used `COMPOSITE`
      throughout as a result - every `classCode`/`moodCode` and `code`/`codeSystem` pair, not one
      attribute picked per element - until the `codeSystemId` auto-check below gave `code`/`codeSystem`
      pairs specifically a one-field alternative; `classCode`/`moodCode` and `typeCode`/`inversionInd`
      pairs (two unrelated attributes, not a value-plus-its-vocabulary relationship) still need it.
- **No `templateId`-based disambiguation.** The engine matches a child by element name at a given
  parent position, with no way to say "this schema row applies only when the child's nested
  `templateId` is X." This never bites within one section's own vertical nesting (each nesting depth
  has a different parent, so no collision) — confirmed by `hl7CcdaAllergy` successfully validating a
  full, 3-level-deep, 2-entry repeating section. It would bite modeling a *whole* CCD document at once,
  since every clinical section (Problems, Medications, Allergies, ...) is generically
  `<component><section>` under the same `structuredBody` parent, and the engine has no way to tell
  them apart. Scope a schema to one section (or one template) at a time, not the whole document, until
  this exists.
- **Not every real-world timestamp format is ISO-8601.** A real CDA `effectiveTime` value like
  `199805011145-0800` (`yyyyMMddHHmm±zzzz`) is one example: it does not parse as `DATE` or `DATETIME`
  (both are ISO-8601-only via `TypedPredicateFactory`). Model a field holding this shape as `STRING`
  (optionally with a `regexPattern`) rather than `DATE`/`DATETIME` until/unless a converter for that
  specific non-ISO format is added - this isn't scoped as an HL7-wide feature, just a fallback for
  whichever non-standard formats actually show up in a schema's source documents.

**Audited the full real Schematron/XSD against `hl7CcdaAllergy` (2026-11-24)**, rule by rule across all
five real patterns (errors+warnings), not just the one template a prior pass checked. Found several real
constraints the schema either missed or over-constrained; fixed the ones with a clear, well-scoped fix:

- [x] **No way to express a `SHOULD` (recommended, not required) rule.** `required` only had R/RE/CR/CE/
      O - every real `SHOULD`-tier rule (e.g. CONF 1098-7447: a Reaction Observation under an allergy
      entry is recommended, not mandatory) had to be flattened to either `R` (over-constrains - wrongly
      rejects a conformant document that omits it) or `O` (under-constrains - no signal at all that it's
      recommended). Added `Usage.W`: `requiresPopulated()` like `R`, but `violationIsWarning()` routes
      both `ValidateFormExtract` error-emission sites to `WARNING` instead of `ERROR`. Applied to the two
      real `SHOULD` rules the audit found (`fieldId 30`, `fieldId 39`).
- [x] **No concept of `nullFlavor`.** Every HL7 datatype carries `nullFlavor` as a formal null-with-reason
      marker; the engine had no way to tell a `nullFlavor`-justified blank apart from a careless one, so
      `RE` (accepts any blank) was the only way to tolerate real data using it - a coarser constraint
      than the data actually demonstrates. `FieldData` now captures a `nullFlavor` attribute alongside a
      field's own value; `ConditionalRequirementEvaluator.isPopulated` and
      `ValidateFormExtract.checkConstituentRequired` both treat a blank value with `nullFlavor` as
      populated. Upgraded the two real fields the document exercises this on (`fieldId 20`, `fieldId 40`)
      from `RE` to `R`.
- [x] **`code`/`codeSystem` pairs forced into `COMPOSITE`/`CONSTITUENT` with no alternative**, even though
      `codeSystemId` already existed for exactly this identity. Prompted by comparing against a real
      national (Finnish Kanta) field specification, which expresses this same pairing as metadata on one
      row. `SingleFormFieldValidator` now auto-verifies a sibling `codeSystem` attribute against
      `codeSystemId` whenever a field is `isAttribute=T` and `codeSystemId` is populated, independent of
      dataType - collapsing that shape to one field instead of three. Also surfaced, while applying this:
      three of `hl7CcdaAllergy`'s four fixed `code`/`codeSystem` pairs (`fieldId` 8, 37, 51) had a
      `codeSystemId` set that no real CONF rule actually asserts - invented when the fixture was first
      built, not reproduced from the real pattern. Those three now leave `codeSystemId` blank; the one
      real rule (`fieldId 17`, CONF 1098-32153) keeps it and is the one this feature actually verifies.
- **Criticality Observation isn't modeled.** A real, separate, optional sub-template (`SHOULD`, CONF
  1098-32910, template `2.16.840.1.113883.10.20.22.4.145`) nested under the Allergy-Intolerance
  Observation via its own `SUBJ`/`entryRelationship` wrapper - not a trimmed-for-focus omission like
  `author`, a genuinely separate piece of the real template family nobody had modeled yet. Deliberately
  left out of this pass. Mechanically the same wrapper+nested-observation shape already used four times
  over; the real source document doesn't contain one either, so adding it would be schema-only, untested
  scaffolding unless a real instance is found (or spliced in) to validate against.
- **A rule conditioned on an optional element's own existence has no column to attach to.** Two real
  branch rules (CONF 1098-32912/32937: *if* an optional `SUBJ`-wrapped nested observation appears
  directly under this observation, its `inversionInd` must be `true`) aren't representable by a required/
  conditional-required column today, since there's no schema row for the optional element at all. Turns
  out this is NOT a hard limitation, though: an optional `COMPOSITE` (`required=O` or `W`) with a fixed-
  value `CONSTITUENT` works, because a constituent's required/populated check only ever runs for a
  `CompositeField` instance that actually exists in the parsed tree - an absent optional composite
  produces no such instance, so the constituent check simply never fires for it. Not yet verified that an
  entirely-absent *optional* `COMPOSITE` (as opposed to a required one, or an optional plain field like
  Reaction's `high`) actually produces no tree node at all; every composite in this codebase's test
  history so far has been required. Worth a quick isolated fixture before relying on it.

A `CodedFormat`/`CodeSystemDisplay` column (pipe-delimited C/S/N/F letters selecting one of four
code+codeSystem+displayName XML shapes, including a single "full code" value combining codeSystem and
code into one dotted string) was proposed and declined: it bundles two different mechanisms (reading
multiple attributes vs. parsing one combined value apart) behind one column whose values aren't actually
composable despite the pipe-delimited list syntax, "other terms allowed" left its scope open-ended, and
the "full code" shape has no basis in any real CDA document seen in this project - every real example
uses separate `code`/`codeSystem` attributes, never a combined one. The underlying need (one row for a
real code+codeSystem pair) was real; `codeSystemId`'s auto-check above addresses it with no new column.

## Phase 4 — Design and implement program output

No structured output exists today — `FormDebugPrinter` is a plain human-readable `println` tree
walker, not built for machine consumption, and `main()` has no return value beyond printing error
logs. This is the open question from the very start of the project: stay in Java, convert to
Protobuf, or export validated XML/JSON. Design once there's a concrete consumer/use case in mind.

## Phase 5 — Reprocessing a form (placeholder, not yet scheduled)

Idea: for a form already parsed and validated and still in memory, allow small corrective edits
(e.g. changing one field's dataType) without a full CSV-edit-and-reimport cycle.

Explicitly not to be over-built when we get here: editing the CSV and reimporting the form is almost
always going to be faster than an in-memory patch mechanism, so this should stay small in scope —
figure out the minimal shape once there's an actual need in front of us, not ahead of time.
