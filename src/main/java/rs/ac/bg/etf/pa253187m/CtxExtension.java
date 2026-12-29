package rs.ac.bg.etf.pa253187m;

import org.antlr.v4.runtime.ParserRuleContext;

import rs.ac.bg.etf.pa253187m.symbols.*;

public class CtxExtension extends ParserRuleContext{
    public Symbol ctxSymbol = null;

    public CtxExtension() {
        super();
    }

    public CtxExtension(ParserRuleContext parent, int invokingStateNumber) {
        super(parent, invokingStateNumber);
    }
}
