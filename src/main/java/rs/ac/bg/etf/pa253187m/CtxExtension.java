package rs.ac.bg.etf.pa253187m;

import org.antlr.v4.runtime.ParserRuleContext;

import rs.ac.bg.etf.pa253187m.symbols.Symbol.SymbolType;

public class CtxExtension extends ParserRuleContext{
    public SymbolType type = SymbolType.VOID;

    public CtxExtension() {
        super();
    }

    public CtxExtension(ParserRuleContext parent, int invokingStateNumber) {
        super(parent, invokingStateNumber);
    }
}
