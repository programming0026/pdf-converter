package com.juniverse.pdf.utils;

/**
 * @author Java Universe
 */
public final class Constants {
  /** Utility class; it must not be instantiated. */
  private Constants() {
  }

  /** MDC key that holds the trace identifier of the current request. */
  public static final String TRACE_TX = "TRACE_TX";

  /** Header used to receive and return the trace identifier. */
  public static final String TRACE_HEADER = "X-Trace-Id";
}
