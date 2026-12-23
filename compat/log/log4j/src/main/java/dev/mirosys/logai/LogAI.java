package dev.mirosys.logai;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The mod's name and its logger.
 *
 * <p>Which logging library is on hand depends on the version: the newer ones speak
 * SLF4J, 1.8.9 and 1.12.2 only Log4j. The calls are written the same either way, so this
 * is the whole of the difference.
 */
public final class LogAI {
	public static final String MOD_ID = "logai";
	public static final Logger LOGGER = LogManager.getLogger("LogAI");

	private LogAI() {
	}
}
