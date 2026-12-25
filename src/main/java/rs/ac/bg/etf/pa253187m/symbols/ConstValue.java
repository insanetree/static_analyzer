package rs.ac.bg.etf.pa253187m.symbols;

import java.util.List;

public sealed interface ConstValue permits ConstValue.IntegerValue, ConstValue.ArrayValue{

public record IntegerValue(int value) implements ConstValue {}

public record ArrayValue(List<ConstValue> value) implements ConstValue {}
}
