package com.spookymvlder.formtools.datatypes;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Usage code for whether a field must be present in a form, and if present whether it must
 * carry a value. Inspired by the HL7 v2 conformance methodology, but written in our own words
 * and using only the codes this project supports.
 */
public enum Usage {
    /** Required and populated. Field must be present and must carry a non-empty value. */
    R("R"),
    /** Required, may be empty. Field must be present, but the value may be empty. */
    RE("RE"),
    /** Conditionally required and populated. Resolves to R when the condition matches, otherwise O. */
    CR("CR"),
    /** Conditionally required, may be empty. Resolves to RE when the condition matches, otherwise O. */
    CE("CE"),
    /** Optional. No constraint on presence or value. */
    O("O"),
    /** Recommended and populated. SHOULD be present and carry a non-empty value; missing or empty is
     * logged as a WARNING, not an ERROR - this is the gap a literal "//TODO new error type" comment in
     * ValidateFormExtract was already flagging before this code existed. For a real-world schema whose
     * source (e.g. HL7 Schematron) distinguishes SHALL from SHOULD, R/RE map to SHALL and W maps to
     * SHOULD; using R for a SHOULD rule over-constrains a document that is otherwise fully conformant. */
    W("W");

    private final String abbreviation;

    Usage(String abbreviation) {
        this.abbreviation = abbreviation;
    }

    public String getAbbreviation() {
        return abbreviation;
    }

    private static final Map<String, Usage> map = Arrays.stream(values())
            .collect(Collectors.toMap(v -> v.abbreviation, v -> v));

    public static Usage valueOfAbbreviation(String abbreviation) {
        return map.get(abbreviation);
    }

    public boolean isConditional() {
        return this == CR || this == CE;
    }

    public boolean requiresPopulated() {
        return this == R || this == CR || this == W;
    }

    /** Whether a violation of this Usage is reported as a WARNING rather than an ERROR. Only W today;
     * kept as its own predicate (rather than inlining `usage == Usage.W` at each call site) so a future
     * conditional-recommended code could opt into the same severity without duplicating that check. */
    public boolean violationIsWarning() {
        return this == W;
    }
}
