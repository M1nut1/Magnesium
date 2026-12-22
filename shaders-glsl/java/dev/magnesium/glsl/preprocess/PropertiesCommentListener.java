package dev.magnesium.glsl.preprocess;

import dev.magnesium.lib.anarres.cpp.DefaultPreprocessorListener;
import dev.magnesium.lib.anarres.cpp.LexerException;
import dev.magnesium.lib.anarres.cpp.Source;

public class PropertiesCommentListener extends DefaultPreprocessorListener {
	private static final String UNKNOWN_PREPROCESSOR_DIRECTIVE = "Unknown preprocessor directive";
	private static final String NOT_A_WORD = "Preprocessor directive not a word";

	@Override
	public void handleError(Source source, int line, int column, String msg) throws LexerException {
		// In .properties files, #'s are also used for comments, so ignore these errors
		if (msg.contains(UNKNOWN_PREPROCESSOR_DIRECTIVE) || msg.contains(NOT_A_WORD)) {
			return;
		}
		super.handleError(source, line, column, msg);
	}
}
