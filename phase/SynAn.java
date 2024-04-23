package pins24.phase;

import java.lang.runtime.SwitchBootstraps;

import pins24.common.*;

/**
 * Sintaksni analizator.
 */
public class SynAn implements AutoCloseable {

	/** Leksikalni analizator. */
	private final LexAn lexAn;

	/**
	 * Ustvari nov sintaksni analizator.
	 * 
	 * @param srcFileName ime izvorne datoteke.
	 */
	public SynAn(final String srcFileName) {
		this.lexAn = new LexAn(srcFileName);
	}

	@Override
	public void close() {
		lexAn.close();
	}

	/**
	 * Prevzame leksikalni analizator od leksikalnega analizatorja in preveri, ali
	 * je prave vrste.
	 * 
	 * @param symbol Pricakovana vrsta leksikalnega simbola.
	 * @return Prevzeti leksikalni simbol.
	 */
	public Token check(Token.Symbol symbol) {
		final Token token = lexAn.takeToken();
		if (token.symbol() != symbol)
			throw new Report.Error(token, "Unexpected symbol '" + token.lexeme() + "'.");
		return token;
	}

	/**
	 * Opravi sintaksno analizo.
	 */
	public void parse() {
		parseProgram();
		if (lexAn.peekToken().symbol() != Token.Symbol.EOF)
			Report.warning(lexAn.peekToken(),
					"Unexpected text '" + lexAn.peekToken().lexeme() + "...' at the end of the program.");
	}

	/**
	 * Opravi sintaksno analizo celega programa.
	 */
	private void parseProgram() {
		switch(lexAn.peekToken().symbol()){
			case EOF: throw new Report.Error("Source file can't be empty!");
			default: parseDefinition();
				parseProgram2();
				return;
		}
	}

	private void parseProgram2(){
		switch(lexAn.peekToken().symbol()){
			case EOF: return;
			default: parseProgram();
		}
	}

	private void parseDefinition(){
		switch(lexAn.peekToken().symbol()){
			case FUN: check(Token.Symbol.FUN);
				check(Token.Symbol.IDENTIFIER);
				check(Token.Symbol.LPAREN);
				parseParameters();
				check(Token.Symbol.RPAREN);
				parseDefinition2();
				return;
			case VAR: check(Token.Symbol.VAR);
				check(Token.Symbol.IDENTIFIER);
				check(Token.Symbol.ASSIGN);
				parseInitializers();
			case EOF:return;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private void parseDefinition2(){
		switch(lexAn.peekToken().symbol()){
			case ASSIGN: check(Token.Symbol.ASSIGN);
				parseStatements();
				return;
			default: return;
		}
	}

	private void parseParameters(){
		switch(lexAn.peekToken().symbol()){
			case IDENTIFIER: parseParametersT();
				return;
			case RPAREN: return;
			default:
			throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s. An identifier or an ) is expected.",lexAn.peekToken().lexeme()));
		}
	}

	private void parseParametersT(){
		switch(lexAn.peekToken().symbol()){
			case IDENTIFIER: check(Token.Symbol.IDENTIFIER);
				parseParametersT2();
				return;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private void parseParametersT2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				parseParametersT();
				return;
			default: return;
		}
	}

	private void parseStatement(){
		switch(lexAn.peekToken().symbol()){
			case IF: check(Token.Symbol.IF);
				parseExpression();
				check(Token.Symbol.THEN);
				parseStatements();
				parseStatement3();
				return;
			case WHILE: check(Token.Symbol.WHILE);
				parseExpression();
				check(Token.Symbol.DO);
				parseStatements();
				check(Token.Symbol.END);
				return;
			case LET: check(Token.Symbol.LET);
				parseDefinitionT();
				check(Token.Symbol.IN);
				parseStatements();
				check(Token.Symbol.END);
				return;
			case LPAREN:case ADD:case SUB:case NOT:case PTR:case IDENTIFIER:case CHARCONST:case STRINGCONST: case INTCONST:
				parseExpression();
				parseStatement2();
				return;
			default:
			if(!lexAn.peekToken().lexeme().equals("-1"))
				throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s. A statement is expected.",lexAn.peekToken().lexeme()));
			else
				throw new Report.Error(lexAn.peekToken().location(),String.format("A statement is expected."));
		}
	}

	private void parseStatement2(){
		switch(lexAn.peekToken().symbol()){
			case ASSIGN: check(Token.Symbol.ASSIGN);
				parseExpression();
				return;
			default: return;
		}
	}

	private void parseStatement3(){
		switch(lexAn.peekToken().symbol()){
			case END: check(Token.Symbol.END);
				return;
			case ELSE: check(Token.Symbol.ELSE);
				parseStatements();
				check(Token.Symbol.END);
				return;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private void parseStatements(){
		parseStatement();
		parseStatements2();
	}

	private void parseStatements2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				parseStatements();
				return;
			default: return;
		}
	}

	private void parseDefinitionT(){
		parseDefinition();
		parseDefinitionT2();
	}

	private void parseDefinitionT2(){
		switch(lexAn.peekToken().symbol()){
			case FUN: case VAR: parseDefinitionT();
				return;
			default: return;
		}
	}

	private void parseExpression(){
		switch(lexAn.peekToken().symbol()){
			case THEN: case DO: case EOF:
				if(!lexAn.peekToken().lexeme().equals("-1"))
					throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s. An expression is expected.",lexAn.peekToken().lexeme()));
				else
				throw new Report.Error(lexAn.peekToken().location(),String.format("An expression is expected."));
			default:
				parseOr();
		}
	}


	private void parseOr(){
		parseAnd();
		parseOr2();
	}

	private void parseOr2(){
		switch(lexAn.peekToken().symbol()){
			case OR: check(Token.Symbol.OR);
				parseAnd();
				parseOr2();
				return;
			case LPAREN: check(Token.Symbol.LPAREN);
			check(Token.Symbol.OR);
			parseAnd();
			parseOr2();
			check(Token.Symbol.RPAREN);
			default: return;
		}
	}

	private void parseAnd(){
		parseCompare();
		parseAnd2();
	}

	private void parseAnd2(){
		switch(lexAn.peekToken().symbol()){
			case AND: check(Token.Symbol.AND);
				parseCompare();
				parseAnd2();
				return;
			default: return;
		}
	}

	private void parseCompare(){
		parseAdditive();
		parseCompare2();
	}

	private void parseCompare2(){
		switch(lexAn.peekToken().symbol()){
			case EQU: check(Token.Symbol.EQU);
				parseAdditive();
				return;
			case NEQ: check(Token.Symbol.NEQ);
				parseAdditive();
				return;
			case GTH: check(Token.Symbol.GTH);
				parseAdditive();
				return;
			case LTH: check(Token.Symbol.LTH);
				parseAdditive();
				return;
			case LEQ: check(Token.Symbol.LEQ);
				parseAdditive();
				return;
			case GEQ: check(Token.Symbol.GEQ);
				parseAdditive();
				return;
			default: return;
		}
	}

	private void parseAdditive(){
		parseMultiplative();
		parseAdditive2();
	}

	private void parseAdditive2(){
		switch(lexAn.peekToken().symbol()){
			case ADD: check(Token.Symbol.ADD);
				parseMultiplative();
				parseAdditive2();
				return;
			case SUB: check(Token.Symbol.SUB);
				parseMultiplative();
				parseAdditive2();
				return;
			default: return;
		}
	}

	private void parseMultiplative(){
		parsePrefix();
		parseMultiplative2();
	}

	private void parseMultiplative2(){
		switch(lexAn.peekToken().symbol()){
			case MUL: check(Token.Symbol.MUL);
				parsePrefix();
				parseMultiplative2();
				return;
			case DIV: check(Token.Symbol.DIV);
				parsePrefix();
				parseMultiplative2();
				return;
			case MOD: check(Token.Symbol.MOD);
				parsePrefix();
				parseMultiplative2();
				return;
			default: return;
		}
	}

	private void parsePrefix(){
		switch(lexAn.peekToken().symbol()){
			case NOT: check(Token.Symbol.NOT);
				parsePrefix();
				return;
			case ADD: check(Token.Symbol.ADD);
				parsePrefix();
				return;
			case SUB: check(Token.Symbol.SUB);
				parsePrefix();
				return;
			case PTR: check(Token.Symbol.PTR);
				parsePrefix();
				return;
			default: parsePostfix();
				return;
		}
	}

	private void parsePostfix(){
		parseElement();
		parsePostfix2();
	}

	private void parsePostfix2(){
		switch(lexAn.peekToken().symbol()){
			case PTR: check(Token.Symbol.PTR);
				parsePostfix2();
				return;
			default: return;
		}
	}

	private void parseElement(){
		switch(lexAn.peekToken().symbol()){
			case IDENTIFIER: check(Token.Symbol.IDENTIFIER);
				parseElement1();
				return;
			case LPAREN: check(Token.Symbol.LPAREN);
			parseExpression();
			check(Token.Symbol.RPAREN);
			return;
			default:parseConst();
		}
		
	}

	private void parseElement1(){
		switch(lexAn.peekToken().symbol()){
			case LPAREN:check(Token.Symbol.LPAREN);
				parseArguments();
				check(Token.Symbol.RPAREN);
				return;
			default:return;
		}
	}

	private void parseArguments(){
		switch(lexAn.peekToken().symbol()){
			case LPAREN: case INTCONST: case STRINGCONST: case CHARCONST: case IDENTIFIER: case ADD: case SUB: case NOT: case PTR:
				parseExpressionT();
				return;
			default:return;
		}
	}

	private void parseExpressionT(){
		parseExpression();
		parseExpressionT2();
	}

	private void parseExpressionT2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				parseExpressionT();
				return;
			default:return;
		}
	}

	private void parseInitializers(){
		switch(lexAn.peekToken().symbol()){
			case INTCONST: case STRINGCONST: case CHARCONST:
				parseInitializersT();
				return;
			default:return;
		}
	}

	private void parseInitializersT(){
		parseInitializer();
		parseInitializersT2();
	}

	private void parseInitializersT2(){
		switch(lexAn.peekToken().symbol()){
			case COMMA: check(Token.Symbol.COMMA);
				parseInitializersT();
				return;
			default:return;
		}
	}

	private void parseInitializer(){
		switch(lexAn.peekToken().symbol()){
			case CHARCONST: check(Token.Symbol.CHARCONST);
				return;
			case STRINGCONST: check(Token.Symbol.STRINGCONST);
				return;
			case INTCONST: check(Token.Symbol.INTCONST);
				parseInitializer2();
				return;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	private void parseInitializer2(){
		switch(lexAn.peekToken().symbol()){
			case MUL: check(Token.Symbol.MUL);
				parseConst();
				return;
			default:return;
		}
	}

	private void parseConst(){
		switch(lexAn.peekToken().symbol()){
			case CHARCONST: check(Token.Symbol.CHARCONST);
				return;
			case STRINGCONST: check(Token.Symbol.STRINGCONST);
				return;
			case INTCONST: check(Token.Symbol.INTCONST);
				return;
			default: throw new Report.Error(lexAn.peekToken().location(),String.format("Unexpected token: %s",lexAn.peekToken().lexeme()));
		}
	}

	/*
	parseAssign(); // TODO: nadomesti z ustrezno metodo
		return;
	 * Metode parseAssign, parseVal in parseAdds predstavljajo
	 * implementacijo sintaksnega analizatorja za gramatiko
	 *
	 * 
	 * assign -> ID ASSIGN val .
	 * val -> INTCONST ops .
	 * ops -> .
	 * ops -> ADD ops .
         * ops -> SUB ops .
	 * 
	 * Te produkcije _niso_ del gramatike za PINS'24, ampak
	 * so namenjene zgolj in samo ilustraciji, kako se
	 * napise majhen sintaksni analizator.
	 */

	private void parseAssign() {
		switch (lexAn.peekToken().symbol()) {
		case IDENTIFIER:
			check(Token.Symbol.IDENTIFIER);
			check(Token.Symbol.ASSIGN);
			parseVal();
			return;
		default:
			throw new Report.Error(lexAn.peekToken(), "An identifier expected.");
		}
	}

	private void parseVal() {
		switch (lexAn.peekToken().symbol()) {
		case INTCONST:
			check(Token.Symbol.INTCONST);
			parseAdds();
			return;
		default:
			throw new Report.Error(lexAn.peekToken(), "An integer constant expected.");
		}
	}

	private void parseAdds() {
		switch (lexAn.peekToken().symbol()) {
		case ADD:
			check(Token.Symbol.ADD);
			parseAdds();
			return;
		case SUB:
			check(Token.Symbol.SUB);
			parseAdds();
			return;
		case EOF:
			return;
		default:
			throw new Report.Error(lexAn.peekToken(), "An operator expected.");
		}
	}

	// --- ZAGON ---

	/**
	 * Zagon sintaksnega analizatorja kot samostojnega programa.
	 * 
	 * @param cmdLineArgs Argumenti v ukazni vrstici.
	 */
	public static void main(final String[] cmdLineArgs) {
		System.out.println("This is PINS'24 compiler (syntax analysis):");

		try {
			if (cmdLineArgs.length == 0)
				throw new Report.Error("No source file specified in the command line.");
			if (cmdLineArgs.length > 1)
				Report.warning("Unused arguments in the command line.");

			try (SynAn synAn = new SynAn(cmdLineArgs[0])) {
				synAn.parse();
			}

			// Upajmo, da kdaj pridemo to te tocke.
			// A zavedajmo se sledecega:
			// 1. Prevod je zaradi napak v programu lahko napacen :-o
			// 2. Izvorni program se zdalec ni tisto, kar je programer hotel, da bi bil ;-)
			Report.info("Done.");
		} catch (Report.Error error) {
			// Izpis opisa napake.
			System.err.println(error.getMessage());
			System.exit(1);
		}
	}

}
