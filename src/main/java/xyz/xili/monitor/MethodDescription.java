package xyz.xili.monitor;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.stream.Collectors;

public class MethodDescription {
    private final String className;
    private final String methodName;
    private final Integer modifier;
    private final String returnType;
    private final List<ParamDefinition> paramDefinitions;

    @Override
    public String toString() {
        return String.format("%s %s %s#%s (%s)", Modifier.toString(modifier), returnType, className, methodName, paramDefinitions.stream().map(ParamDefinition::getType).collect(Collectors.joining(", ")));
    }

    MethodDescription(String className, String methodName, Integer modifier, String returnType, List<ParamDefinition> paramDefinitions) {
        this.className = className;
        this.methodName = methodName;
        this.modifier = modifier;
        this.returnType = returnType;
        this.paramDefinitions = paramDefinitions;
    }

    public static MethodDescriptionBuilder builder() {
        return new MethodDescriptionBuilder();
    }

    public static class MethodDescriptionBuilder {
        private String className;
        private String methodName;
        private Integer modifier;
        private String returnType;
        private List<ParamDefinition> paramDefinitions;


        public MethodDescriptionBuilder className(String className) {
            this.className = className;
            return this;
        }

        public MethodDescriptionBuilder methodName(String methodName) {
            this.methodName = methodName;
            return this;
        }

        public MethodDescriptionBuilder modifier(Integer modifier) {
            this.modifier = modifier;
            return this;
        }

        public MethodDescriptionBuilder returnType(String returnType) {
            this.returnType = returnType;
            return this;
        }

        public MethodDescriptionBuilder paramDefinitions(List<ParamDefinition> paramDefinitions) {
            this.paramDefinitions = paramDefinitions;
            return this;
        }

        public MethodDescription build() {
            return new MethodDescription(this.className, this.methodName, this.modifier, this.returnType, this.paramDefinitions);
        }
    }
}
