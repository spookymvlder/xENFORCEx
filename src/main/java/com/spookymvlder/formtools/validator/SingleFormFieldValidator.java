package com.spookymvlder.formtools.validator;

import com.spookymvlder.formtools.datatypes.CodeConstraintMatcher;
import com.spookymvlder.formtools.datatypes.CodeSystem;
import com.spookymvlder.formtools.datatypes.ErrorEntry;
import com.spookymvlder.formtools.datatypes.FieldDataType;
import com.spookymvlder.formtools.datatypes.TypedPredicateFactory;
import com.spookymvlder.formtools.datatypes.fieldproperties.FieldCodeSpec;
import com.spookymvlder.formtools.datatypes.fieldproperties.FieldProperty;
import com.spookymvlder.formtools.datatypes.fieldproperties.FieldValueRestriction;
import com.spookymvlder.formtools.datatypes.fields.CompositeField;
import com.spookymvlder.formtools.datatypes.fields.ContainerField;
import com.spookymvlder.formtools.datatypes.fields.FieldData;
import com.spookymvlder.formtools.datatypes.fields.FormField;
import com.spookymvlder.formtools.datatypes.fields.SimpleField;
import com.spookymvlder.formtools.settings.CodeSystemRegistry;
import com.spookymvlder.formtools.settings.ErrorSettings;
import com.spookymvlder.formtools.utilities.ErrorSeverity;
import com.spookymvlder.formtools.utilities.ErrorSource;
import com.spookymvlder.formtools.utilities.StringUtils;

import java.util.Optional;

public class SingleFormFieldValidator {
    static final ErrorSettings errors = ErrorSettings.getInstance();

    public static void validateWithErrors(FormField field) {
        if (field instanceof SimpleField simpleField) {
            validateSimpleField(simpleField);
        } else if (field instanceof CompositeField compositeField) {
            validateCompositeField(compositeField);
        } else if (field instanceof ContainerField) {
            // No value to validate.
        }
    }

    public static void validateSimpleField(SimpleField field) {
        FieldProperty property = field.getProperty();
        FieldData data = field.getValue();
        if (data == null) {
            return;
        }
        String value = data.getValue();
        // Empty values are handled by required-field checks; skip value rules.
        if (StringUtils.isNullOrEmpty(value)) {
            return;
        }
        validateValueAgainstProperty(data, property);
    }

    /**
     * Each constituent is validated independently against its own FieldProperty, exactly as a
     * SimpleField's value would be - required/populated-ness for a constituent is checked
     * separately, in ValidateFormExtract (which has access to the whole form tree); this only
     * validates a value already known to be present.
     */
    public static void validateCompositeField(CompositeField field) {
        for (FieldProperty constituent : field.getProperty().getRelation().getConstituents()) {
            FieldData data = field.getConstituent(constituent.getIdentity().getDisplayName());
            if (data == null) {
                continue;
            }
            String value = data.getValue();
            if (StringUtils.isNullOrEmpty(value)) {
                continue;
            }
            validateValueAgainstProperty(data, constituent);
        }
    }

    private static void validateValueAgainstProperty(FieldData data, FieldProperty property) {
        String value = data.getValue();
        FieldValueRestriction restriction = property.getValueRestriction();
        FieldDataType dataType = restriction.getDataType();

        validateCodeSystemAttribute(data, property);

        if (dataType != null) {
            if (dataType.isNumeric()) {
                validateOrderedValue(value, property, "numeric value");
            } else if (dataType == FieldDataType.BOOLEAN) {
                validateBoolean(value, property);
            } else if (dataType == FieldDataType.DATE) {
                validateOrderedValue(value, property, "ISO-8601 date (yyyy-MM-dd)");
            } else if (dataType == FieldDataType.TIME) {
                validateOrderedValue(value, property, "ISO-8601 time (HH:mm[:ss])");
            } else if (dataType == FieldDataType.DATETIME) {
                validateOrderedValue(value, property, "ISO-8601 datetime (yyyy-MM-ddTHH:mm[:ss])");
            } else if (dataType == FieldDataType.GYEAR) {
                validateOrderedValue(value, property, "ISO-8601 year (yyyy)");
            } else if (dataType == FieldDataType.GYEARMONTH) {
                validateOrderedValue(value, property, "ISO-8601 year-month (yyyy-MM)");
            } else if (dataType == FieldDataType.GMONTH) {
                validateOrderedValue(value, property, "month (1-12, #N index, or month name)");
            } else if (dataType == FieldDataType.GDAY) {
                validateOrderedValue(value, property, "day of month (---DD or 1-31)");
            } else if (dataType == FieldDataType.GMONTHDAY) {
                validateOrderedValue(value, property, "ISO-8601 month-day (--MM-DD)");
            } else if (dataType == FieldDataType.DURATION) {
                validateOrderedValue(value, property, "ISO-8601 duration (PnDTnHnMn.nS)");
            } else if (dataType == FieldDataType.CHARACTER) {
                validateCharacter(value, property);
            } else if (dataType == FieldDataType.CODED_VALUE) {
                validateCodedValue(value, property);
            }
        }

        // Gated on supportsLength() rather than always running: for an ordered type (DATE, numeric,
        // ...) the string representation is already fixed by parsing, so a length constraint there
        // would be either always true or impossible, never a meaningful check. Expanding which types
        // accept minLength/maxLength is a one-line change to FieldDataType.supportsLength() alone.
        if (dataType != null && dataType.supportsLength()) {
            validateLength(value, property);
        }
        // ENUMERATION membership is settled upstream in ProcessFormExtract, which resolves #N index
        // references and case-insensitive matches before reporting a value it could not canonicalize.
        // Re-checking here only produced a second message for the same problem, with less detail.
        validateRegex(value, property);
    }

    /**
     * Independent of dataType, and only meaningful when this field reads its own value from an XML
     * attribute (isAttribute=T): if codeSystemId is populated, the engine also reads a sibling
     * "codeSystem" attribute off the SAME node (captured by FormParser alongside the field's own
     * value) and requires it to equal codeSystemId exactly. Lets a schema express a coded
     * attribute's real code+codeSystem pairing - the single most common composite shape in this
     * codebase's own HL7 example - as one field instead of a COMPOSITE plus a second CONSTITUENT
     * whose only job was independently re-reading "codeSystem". A field with no codeSystemId set
     * (the common case) is untouched; this never fires for one.
     */
    private static void validateCodeSystemAttribute(FieldData data, FieldProperty property) {
        if (!property.getValueRestriction().getAttribute()) {
            return;
        }
        String expected = property.getCodeSpec().getCodeSystemId();
        if (StringUtils.isNullOrEmpty(expected)) {
            return;
        }
        String actual = data.getCodeSystemAttributeValue();
        if (!expected.equals(actual)) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + "'s codeSystem attribute ('"
                            + (StringUtils.isNullOrEmpty(actual) ? "(absent)" : actual)
                            + "') does not match its declared codeSystemId ('" + expected + "').",
                    ErrorSeverity.ERROR));
        }
    }

    private static void validateOrderedValue(String value, FieldProperty property, String formatHint) {
        FieldDataType dataType = property.getValueRestriction().getDataType();
        if (!TypedPredicateFactory.isParseable(value, dataType)) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "A form field for FieldProperty " + property.getFieldId() + " has been assigned a value " +
                            "that cannot be parsed as a " + formatHint + ".",
                    ErrorSeverity.ERROR));
            return;
        }
        validateValueRange(value, property);
    }

    private static void validateValueRange(String value, FieldProperty property) {
        FieldValueRestriction restriction = property.getValueRestriction();
        FieldDataType dataType = restriction.getDataType();
        String rangeStart = restriction.getRangeStart();
        String rangeEnd = restriction.getRangeEnd();
        if (rangeStart == null && rangeEnd == null) {
            return;
        }

        if (rangeStart != null) {
            Integer cmp = TypedPredicateFactory.compareValueToBound(value, rangeStart, dataType);
            if (cmp != null) {
                boolean inclusive = restriction.getRangeStartInclusive();
                if (inclusive ? cmp < 0 : cmp <= 0) {
                    errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                            "A form field for FieldProperty " + property.getFieldId() + " has been assigned a value " +
                                    "that is less than the minimum range accepted for the field.",
                            ErrorSeverity.ERROR));
                }
            }
        }
        if (rangeEnd != null) {
            Integer cmp = TypedPredicateFactory.compareValueToBound(value, rangeEnd, dataType);
            if (cmp != null) {
                boolean inclusive = restriction.getRangeEndInclusive();
                if (inclusive ? cmp > 0 : cmp >= 0) {
                    errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                            "FieldProperty " + property.getFieldId() + " has been assigned a value that is greater than " +
                                    "the maximum range accepted for the field.",
                            ErrorSeverity.ERROR));
                }
            }
        }
    }

    //TODO confirm accepted boolean input formats once decided in import spec.
    private static void validateBoolean(String value, FieldProperty property) {
        String normalized = value.trim().toLowerCase();
        if (!normalized.equals("true") && !normalized.equals("false")
                && !normalized.equals("t") && !normalized.equals("f")
                && !normalized.equals("1") && !normalized.equals("0")) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + " has been assigned a value that " +
                            "cannot be parsed as a boolean.",
                    ErrorSeverity.ERROR));
        }
    }

    private static void validateCharacter(String value, FieldProperty property) {
        if (value.length() != 1) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + " is typed as CHARACTER but has been " +
                            "assigned a value of length " + value.length() + ".",
                    ErrorSeverity.ERROR));
        }
    }

    /**
     * codeSystemCode (a schema-declared literal/range/prefix constraint) is checked unconditionally
     * whenever populated - it never depends on an import having happened. Membership against a fully
     * imported CodeSystem is opt-in (codeSystemEnforceValues) and, per design, a code-system stub
     * (identity known, no code list loaded yet) is not itself an error: it's reported as a
     * NOTIFICATION so the gap is visible without blocking a document that's otherwise valid by every
     * check that IS available.
     */
    private static void validateCodedValue(String value, FieldProperty property) {
        FieldCodeSpec codeSpec = property.getCodeSpec();

        if (codeSpec.getCodeSystemCode() != null && !codeSpec.getCodeSystemCode().isEmpty()) {
            if (!CodeConstraintMatcher.matches(value, codeSpec.getCodeSystemCode())) {
                errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                        "FieldProperty " + property.getFieldId() + " has a value that does not satisfy its "
                                + "declared codeSystemCode constraint.",
                        ErrorSeverity.ERROR));
                return;
            }
        }

        if (!codeSpec.getCodeSystemEnforceValues()) {
            return;
        }

        Optional<CodeSystem> codeSystem = CodeSystemRegistry.getInstance().find(codeSpec.getCodeSystemId());
        if (codeSystem.isEmpty() || codeSystem.get().isStub()) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "Value validation was requested for codeSystemId " + codeSpec.getCodeSystemId()
                            + " but no code list is loaded for it yet.",
                    ErrorSeverity.NOTIFICATION));
            return;
        }

        boolean found = codeSystem.get().getCodeValues().stream()
                .anyMatch(entry -> value.equals(entry.getCode()));
        if (!found) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + " has a value that is not a valid code in "
                            + codeSystem.get().displayLabel() + ".",
                    ErrorSeverity.ERROR));
        }
    }

    private static void validateLength(String value, FieldProperty property) {
        FieldValueRestriction restriction = property.getValueRestriction();
        Integer minLength = restriction.getMinLength();
        Integer maxLength = restriction.getMaxLength();

        if (minLength != null && value.length() < minLength) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + " has been assigned a value that is " +
                            "shorter than the minimum length of " + minLength + ".",
                    ErrorSeverity.ERROR));
        }
        if (maxLength != null && value.length() > maxLength) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + " has been assigned a value that is " +
                            "longer than the maximum length of " + maxLength + ".",
                    ErrorSeverity.ERROR));
        }
    }

    private static void validateRegex(String value, FieldProperty property) {
        String pattern = property.getValueRestriction().getRegexPattern();
        if (StringUtils.isNullOrEmpty(pattern)) {
            return;
        }
        try {
            if (!value.matches(pattern)) {
                errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                        "FieldProperty " + property.getFieldId() + " has been assigned a value that " +
                                "does not match the required pattern.",
                        ErrorSeverity.ERROR));
            }
        } catch (java.util.regex.PatternSyntaxException e) {
            errors.addToCurrentLog(new ErrorEntry(ErrorSource.FORM_EXTRACT_VALIDATION,
                    "FieldProperty " + property.getFieldId() + " has an invalid regex pattern: " +
                            e.getMessage(),
                    ErrorSeverity.ERROR));
        }
    }
}
