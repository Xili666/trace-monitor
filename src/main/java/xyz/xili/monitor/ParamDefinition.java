package xyz.xili.monitor;

public class ParamDefinition {
    private final String type;
    private final boolean primitive;

    public ParamDefinition(String type, boolean primitive) {
        this.type = type;
        this.primitive = primitive;
    }

    public String getType() {
        return type;
    }

    public boolean isPrimitive() {
        return primitive;
    }

}
