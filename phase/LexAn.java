package pins24.phase;

import java.io.*;
import pins24.common.*;
import pins24.common.Token.Symbol;

/**
 * Leksikalni analizator.
 */
public class LexAn implements AutoCloseable {

	/** Izvorna datoteka. */
	private final Reader srcFile;

	/**
	 * Ustvari nov leksikalni analizator.
	 * 
	 * @param srcFileName Ime izvorne datoteke.
	 */
	public LexAn(final String srcFileName) {
		try {
			srcFile = new BufferedReader(new InputStreamReader(new FileInputStream(new File(srcFileName))));
			nextChar(); // Pripravi prvi znak izvorne datoteke (glej {@link nextChar}).
		} catch (FileNotFoundException __) {
			throw new Report.Error("Source file '" + srcFileName + "' not found.");
		}
	}

	@Override
	public void close() {
		try {
			srcFile.close();
		} catch (IOException __) {
			throw new Report.Error("Cannot close source file.");
		}
	}

	/** Trenutni znak izvorne datoteke (glej {@link nextChar}). */
	private int buffChar = '\n';

	/** Vrstica trenutnega znaka izvorne datoteke (glej {@link nextChar}). */
	private int buffCharLine = 0;

	/** Stolpec trenutnega znaka izvorne datoteke (glej {@link nextChar}). */
	private int buffCharColumn = 0;

	/**
	 * Prebere naslednji znak izvorne datoteke.
	 * 
	 * Izvorno datoteko beremo znak po znak. Trenutni znak izvorne datoteke je
	 * shranjen v spremenljivki {@link buffChar}, vrstica in stolpec trenutnega
	 * znaka izvorne datoteke sta shranjena v spremenljivkah {@link buffCharLine} in
	 * {@link buffCharColumn}.
	 * 
	 * Zacetne vrednosti {@link buffChar}, {@link buffCharLine} in
	 * {@link buffCharColumn} so {@code '\n'}, {@code 0} in {@code 0}: branje prvega
	 * znaka izvorne datoteke bo na osnovi vrednosti {@code '\n'} spremenljivke
	 * {@link buffChar} prvemu znaku izvorne datoteke priredilo vrstico 1 in stolpec
	 * 1.
	 * 
	 * Pri branju izvorne datoteke se predpostavlja, da je v spremenljivki
	 * {@link buffChar} ves "cas veljaven znak. Zunaj metode {@link nextChar} so vse
	 * spremenljivke {@link buffChar}, {@link buffCharLine} in
	 * {@link buffCharColumn} namenjene le branju.
	 * 
	 * Vrednost {@code -1} v spremenljivki {@link buffChar} pomeni konec datoteke
	 * (vrednosti spremenljivk {@link buffCharLine} in {@link buffCharColumn} pa
	 * nista ve"c veljavni).
	 */
	private void nextChar() {
		try {
			switch (buffChar) {
			case -2: // Noben znak "se ni bil prebran.
				buffChar = srcFile.read();
				buffCharLine = buffChar == -1 ? 0 : 1;
				buffCharColumn = buffChar == -1 ? 0 : 1;
				return;
			case -1: // Konec datoteke je bil "ze viden.
				return;
			case '\n': // Prejsnji znak je koncal vrstico, zacne se nova vrstica.
				buffChar = srcFile.read();
				buffCharLine = buffChar == -1 ? buffCharLine : buffCharLine + 1;
				buffCharColumn = buffChar == -1 ? buffCharColumn : 1;
				return;
			case '\t': // Prejsnji znak je tabulator, ta znak je morda potisnjen v desno.
				buffChar = srcFile.read();
				while (buffCharColumn % 8 != 0)
					buffCharColumn += 1;
				buffCharColumn += 1;
				return;
			default: // Prejsnji znak je brez posebnosti.
				buffChar = srcFile.read();
				buffCharColumn += 1;
				return;
			}
		} catch (IOException __) {
			throw new Report.Error("Cannot read source file.");
		}
	}


	private int charFromHex(String hex){
		int ret = 0;
		for(int i = hex.length() - 1; i >= 0; i--) {
			char c = hex.charAt(i);
			if(c >= 'A' && c <= 'F') 
				ret += (c - 'A' + 10) * Math.pow(16, hex.length() - 1 - i);
			else if(c >= '0' && c <= '9')
				ret += (c - '0') * Math.pow(16, hex.length() - 1 - i);
			else 
				return -1;
		}
		return (char) ret;
	}

	private String getWholeString(){
		String ret="";
		while(buffChar!='"'){
			if(buffChar=='\n' || buffChar==13|| buffChar==-1)
				throw new Report.Error(new Report.Location(buffCharLine,buffCharColumn-ret.length()-1,buffCharLine, buffCharColumn),String.format("String not finished: \"%s",ret));
			if(!(buffChar>=32 && buffChar<=126))
			throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Unexpected character: \"%c\"",buffChar));
			if(buffChar=='\\'){
				nextChar();
				switch(buffChar){
					case'n': ret+="\\n";nextChar();break;
					case'\\':ret+="\\\\";nextChar();break;
					case'"':ret+="\\\"";nextChar();break;
					default:
					int tmpChar = buffChar;
					nextChar();
					int hexChar = charFromHex(String.format("%c%c", tmpChar,buffChar));
					if(hexChar>=32 && hexChar<=126)
						ret+=(char)hexChar;
					else
						throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-2,buffCharLine,buffCharColumn),String.format("Unexpected hex character"));
					nextChar();
					break;
				}
			}
			else{
				ret+=(char)buffChar;
				nextChar();
			}
		}
		return ret;
	}

	private String getWholeInt(){
		String ret="";
		while(buffChar>='0'&&buffChar<='9' || ((buffChar>='a' && buffChar<='z')||(buffChar>='A'&& buffChar<='Z')||buffChar=='_')){
			if(buffChar=='\n' || buffChar==13 || buffChar==-1)
				throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Unexpected character: \"%c\"",buffChar));
			if((buffChar>='a' && buffChar<='z')||(buffChar>='A'&& buffChar<='Z')||buffChar=='_')
				throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Identifiers can't start with numbers"));
			ret+=(char)buffChar;
			nextChar();
		}
		return ret;
	}

	private String getWholeWord(){
		String ret="";
		while((buffChar>='a' && buffChar<='z') || (buffChar>='A' && buffChar<='Z') || (buffChar>='0' && buffChar<='9') || buffChar == '_'){
			ret+=(char)buffChar;
			nextChar();
		}
		return ret;
	}

	private void skipThisLine(){
		int startingCharLine = buffCharLine;
		while(buffCharLine<=startingCharLine){
			nextChar();
		}
	}

	/**
	 * Trenutni leksikalni simbol.
	 * 
	 * "Ce vrednost spremenljivke {@code buffToken} ni {@code null}, je simbol "ze
	 * prebran iz vhodne datoteke, ni pa "se predan naprej sintaksnemu analizatorju.
	 * Ta simbol je dostopen z metodama {@link peekToken} in {@link takeToken}.
	 */
	private Token buffToken = null;

	/**
	 * Prebere naslednji leksikalni simbol, ki je nato dostopen preko metod
	 * {@link peekToken} in {@link takeToken}.
	 */
	private void nextToken() {
		while(true){
			switch(buffChar){
				case'0':case'1':case'2':case'3':case'4':case'5':case'6':case'7':case'8':case'9': int curIntLine  = buffCharLine; int curIntColumn = buffCharColumn;
					String tmpInt = getWholeInt();
					buffToken = new Token(new Report.Location(curIntLine, curIntColumn,buffCharLine, buffCharColumn-1), Symbol.INTCONST, tmpInt);
					return;
				//characterji
				case '\'': nextChar();
					int tmpChar=buffChar;
					if(buffChar=='\'')
					throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn),String.format("Characters can't be empty!"));
					nextChar();
					if(tmpChar=='\\'){
						tmpChar=buffChar;
						nextChar();
						if(buffChar == '\''){
								nextChar();
								if(tmpChar=='n')
									buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-4,buffCharLine, buffCharColumn-1), Symbol.CHARCONST,String.format("'\\%c'", 'n'));
								else if(tmpChar=='\'')
									buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-4,buffCharLine, buffCharColumn-1), Symbol.CHARCONST,String.format("'\\%c'", '\''));
								else if(tmpChar=='\\')
									buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-4,buffCharLine, buffCharColumn-1), Symbol.CHARCONST,String.format("'\\%c'", '\\'));
								return;
							}
							else{
								int secondChar = buffChar;
								if(buffChar!=-1&&buffChar!=13&&buffChar!='\n'){
								nextChar();
								if(buffChar=='\''){
									nextChar();
									int hexChar = charFromHex(String.format("%c%c", tmpChar,secondChar));
									if(hexChar>=32 && hexChar<=126)
										buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-5,buffCharLine, buffCharColumn-1), Symbol.CHARCONST,String.format("'%c'", hexChar));
									else
										throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-4,buffCharLine,buffCharColumn-2),String.format("Unexpected hex character"));
									return;
								}
								else
								throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-2),String.format("Character not closed!"));
								}
								else
									if(buffChar!=-1&&buffChar!=13&&buffChar!='\n')
										throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-2),String.format("Character \"'\" not closed"));
									else
										throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-2),String.format("Character not closed!"));

							}
						}
					else if(buffChar == '\''){
						nextChar();
						if(tmpChar>=32 && tmpChar<=126)
							buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-3,buffCharLine, buffCharColumn-1), Symbol.CHARCONST, String.format("'%c'", tmpChar));
						else
							throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Unexpected character: \"%c\"",buffChar));
						return;
					}
					else
					if(tmpChar<32 || tmpChar>126)
						throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-1),String.format("Not a valid character!"));
					else if(buffChar!=-1&&buffChar!=13&&buffChar!='\n')
						throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Character \"'\" not closed"));
					else
						throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Character not closed!"));
				//nizi:
				case '"': int curStringLine  = buffCharLine; int curStringColumn = buffCharColumn;
					nextChar();
					String tmpString = getWholeString();
					buffToken = new Token(new Report.Location(curStringLine, curStringColumn,buffCharLine, buffCharColumn), Symbol.STRINGCONST, "\"" + tmpString + "\"");
					nextChar();
					return;
				//simboli:
				case '=': nextChar();
					if(buffChar == '='){
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn), Symbol.EQU, "==");
						nextChar();
					}
					else
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1), Symbol.ASSIGN, "=");
					return;
				case '|':nextChar();
					if(buffChar == '|'){
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn), Symbol.OR, "||");
						nextChar();
						return;
					}
					else{
						throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-1),String.format("Unexpected character: |. Did you mean ||?"));
					}
				case '!':nextChar();
					if(buffChar == '='){
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn), Symbol.NEQ, "!=");
						nextChar();
					}
					else
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.NOT, "!");
					return;
				case '>':nextChar();
					if(buffChar == '='){
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn), Symbol.GEQ, ">=");
						nextChar();
					}
					else
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1), Symbol.GTH, ">");
					return;
				case '<':nextChar();
					if(buffChar == '='){
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn), Symbol.LEQ, "<=");
						nextChar();
					}
					else
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1), Symbol.LTH, "<");
					return;
				case '&':nextChar();
					if(buffChar == '&'){
						buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn-1,buffCharLine,buffCharColumn), Symbol.AND, "&&");
						nextChar();
						return;
					}
					else{
						throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn-1),String.format("Unexpected character: &. Did you mean &&?"));
					}
				case '+': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.ADD, "+");
					nextChar();
					return;
				case ',': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.COMMA, ",");
					nextChar();
					return;
				case '-': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.SUB, "-");
					nextChar();
					return;
				case '*': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.MUL, "*");
					nextChar();
					return;
				case '/': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.DIV, "/");
					nextChar();
					return;
				case '%': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.MOD, "%");
					nextChar();
					return;
				case '^': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.PTR, "^");
					nextChar();
					return;
				case '(': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.LPAREN, "(");
					nextChar();
					return;
				case ')': buffToken = new Token(new Report.Location(buffCharLine, buffCharColumn), Symbol.RPAREN, ")");
					nextChar();
					return;
				//Komentarji:
				case '#':
					skipThisLine();
					break;
				//WhiteSpaci:
				case ' ': case 13: case '\t': case '\n': nextChar();
				break;
				case -1:
					buffToken = new Token(new Report.Location(0, 0), Symbol.EOF, "-1");
					return;
				default:
					//keywordi in identifierji
					if((buffChar>='a' && buffChar<='z') || (buffChar>='A' && buffChar<='Z') || buffChar == '_'){
						int curWordLine  = buffCharLine; int curWordColumn = buffCharColumn;
						String word = getWholeWord();
						switch(word){
							case"fun": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.FUN, word);
								return;
							case"var": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.VAR, word);
								return;
							case"if": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.IF, word);
								return;
							case"then": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.THEN, word);
								return;
							case"else": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.ELSE, word);
								return;
							case"while": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.WHILE, word);
								return;
							case"do": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.DO, word);
								return;
							case"let": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.LET, word);
								return;
							case"in": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.IN, word);
								return;
							case"end": buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.END, word);
								return;
							default:
								buffToken = new Token(new Report.Location(curWordLine, curWordColumn,buffCharLine, buffCharColumn-1), Symbol.IDENTIFIER, word);
								return;

						}
						
					}
					throw new Report.Error(new Report.Location(buffCharLine, buffCharColumn),String.format("Unexpected character: \"%c\"",buffChar));
			}
		}
	}

	/**
	 * Vrne trenutni leksikalni simbol, ki ostane v lastnistvu leksikalnega
	 * analizatorja.
	 * 
	 * @return Leksikalni simbol.
	 */
	public Token peekToken() {
		if (buffToken == null)
			nextToken();
		return buffToken;
	}

	/**
	 * Vrne trenutni leksikalni simbol, ki preide v lastnistvo klicoce kode.
	 * 
	 * @return Leksikalni simbol.
	 */
	public Token takeToken() {
		if (buffToken == null)
			nextToken();
		final Token thisToken = buffToken;
		buffToken = null;
		return thisToken;
	}

	// --- ZAGON ---

	/**
	 * Zagon leksikalnega analizatorja kot samostojnega programa.
	 * 
	 * @param cmdLineArgs Argumenti v ukazni vrstici.
	 */
	public static void main(final String[] cmdLineArgs) {
		System.out.println("This is PINS'24 compiler (lexical analysis):");

		try {
			if (cmdLineArgs.length == 0)
				throw new Report.Error("No source file specified in the command line.");
			if (cmdLineArgs.length > 1)
				Report.warning("Unused arguments in the command line.");

			try (LexAn lexAn = new LexAn(cmdLineArgs[0])) {
				while (lexAn.peekToken() != null && lexAn.peekToken().symbol()!= Token.Symbol.EOF)
					System.out.println(lexAn.takeToken());
				System.out.println(lexAn.takeToken());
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
