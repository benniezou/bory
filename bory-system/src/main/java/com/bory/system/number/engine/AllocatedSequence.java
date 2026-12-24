package com.bory.system.number.engine;

/**
 * 一次流水分配的产物
 *
 * @author bory
 */
public class AllocatedSequence
{
    private final Long value;

    private final String formattedValue;

    private final String sequenceKey;

    private final String periodKey;

    public AllocatedSequence(Long value, String formattedValue, String sequenceKey, String periodKey)
    {
        this.value = value;
        this.formattedValue = formattedValue;
        this.sequenceKey = sequenceKey;
        this.periodKey = periodKey;
    }

    public Long getValue() { return value; }

    public String getFormattedValue() { return formattedValue; }

    public String getSequenceKey() { return sequenceKey; }

    public String getPeriodKey() { return periodKey; }
}
