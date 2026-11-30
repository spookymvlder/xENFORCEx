package com.spookymvlder.formtools.datatypes.fields;

import com.spookymvlder.formtools.datatypes.FieldDataType;

import java.util.Objects;

public class FieldData implements FormStructure {
    private String value;
    private FieldDataType dataType;
    private int position;
    // Both captured from the same XML node this field's own value was read from, independent of
    // dataType - null/blank when the document simply doesn't have them. See ValidateFormExtract's
    // populated-ness check (nullFlavor) and SingleFormFieldValidator's CODED_VALUE check (codeSystem).
    private String nullFlavor;
    private String codeSystemAttributeValue;

    public FieldData(String value, FieldDataType dataType, int position) {
        this(value, dataType, position, null, null);
    }

    public FieldData(String value, FieldDataType dataType, int position, String nullFlavor,
                      String codeSystemAttributeValue) {
        this.value = value;
        this.dataType = dataType;
        this.position = position;
        this.nullFlavor = nullFlavor;
        this.codeSystemAttributeValue = codeSystemAttributeValue;
    }

    public String getValue() {
        return value;
    }

    public FieldDataType getDataType() {
        return dataType;
    }

    public int getPosition() {
        return position;
    }

    public String getNullFlavor() {
        return nullFlavor;
    }

    /** True when the XML node this value was read from carried a nullFlavor attribute - a formal,
     * HL7-wide "this is null, and here's why" marker available on every HL7 datatype, independent of
     * this field's own dataType. A required/populated field with a blank value is only a real
     * violation when this is false - a blank value WITH a nullFlavor is a legitimately null value,
     * not an unexplained one. */
    public boolean hasNullFlavor() {
        return nullFlavor != null && !nullFlavor.isBlank();
    }

    public String getCodeSystemAttributeValue() {
        return codeSystemAttributeValue;
    }

    @Override
    public String toString() {
        return "FieldData{" +
                "value='" + value + '\'' +
                ", dataType='" + dataType + '\'' +
                ", position=" + position +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        FieldData fieldData = (FieldData) o;
        return getPosition() == fieldData.getPosition() && Objects.equals(getValue(), fieldData.getValue()) && Objects.equals(getDataType(), fieldData.getDataType());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getValue(), getDataType(), getPosition());
    }
}
