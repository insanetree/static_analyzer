package rs.ac.bg.etf.pa253187m.symbols;

import java.util.Objects;

public class Symbol {
    public enum SymbolType {
        VOID,
        INTEGER,
        MUTEX,
        ARRAY
    }
    
    public enum SymbolKind {
        CONSTANT,
        VARIABLE,
        TYPE,
        FUNCTION,
        PROCESS
    }

    private final SymbolType type;
    private final SymbolKind kind;
    private final String name;

    // For ARRAY types
    private final SymbolType elementType;
    private final int arraySize;

    // For CONSTANT
    private ConstValue value = null;

    private final int id;
    private static int nextId = 0;
    
    public Symbol(SymbolType type, SymbolKind kind, String name, SymbolType elementType, int arraySize) {
        this.type = type;
        this.kind = kind;
        this.name = name;
        this.elementType = elementType;
        this.arraySize = arraySize;
        this.id = ++nextId;
    }
    public Symbol(SymbolType type, SymbolKind kind, String name) {
        this(type, kind, name, null, 0);
    }
    
    public SymbolType getType() {
        return type;
    }

    public SymbolKind getKind() {
        return kind;
    }
    
    public String getName() {
        return name;
    }
    
    public SymbolType getElementType() {
        return elementType;
    }

    public int getArraySize() {
        return arraySize;
    }

    public ConstValue getValue() {
        if (kind != SymbolKind.CONSTANT) {
            throw new IllegalStateException("Symbol is not constant");
        }
        return value;
    }
    public void setValue(ConstValue value) {
        if (kind != SymbolKind.CONSTANT) {
            throw new IllegalStateException("Symbol is not constant");
        }
        this.value = value;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Symbol symbol = (Symbol) obj;
        return id == symbol.id && type == symbol.type && kind == symbol.kind && name.equals(symbol.name);
    }
    
    public int getId() {
        return id;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(type, name);
    }
    
    @Override
    public String toString() {
        return "Symbol{" +
                "type=" + type +
                ", name='" + name + '\'' +
                '}';
    }
}
