package com.juniverse.pdf.filters;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.io.IOException;

/**
 *
 * @author Java Universe
 */
@Component
@Order(1)
public class MaxUploadSizeFilter implements Filter {
	/** Maximum size of an upload, in bytes. */
	private static final long MAX_UPLOAD_SIZE_BYTES = 100L * 1024 * 1024;

	@Override
	public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
			throws IOException, ServletException {
		HttpServletRequest request = (HttpServletRequest) servletRequest;
		HttpServletResponse response = (HttpServletResponse) servletResponse;

		long contentLength = request.getContentLengthLong();
		if (contentLength > MAX_UPLOAD_SIZE_BYTES) {
			long maxMegabytes = MAX_UPLOAD_SIZE_BYTES / 1024 / 1024;
			String message = String.format(
					"El archivo supera el tamaño máximo permitido de %d MB.", maxMegabytes);
			response.sendError(HttpStatus.CONTENT_TOO_LARGE.value(), message);
			return;
		}

		chain.doFilter(servletRequest, servletResponse);
	}
}
