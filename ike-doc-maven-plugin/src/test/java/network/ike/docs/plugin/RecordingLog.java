package network.ike.docs.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A Maven log that keeps its plain info lines, its warnings and its errors, and drops the rest. */
final class RecordingLog implements org.apache.maven.api.plugin.Log {

    final List<String> infos = new ArrayList<>();
    final List<String> warnings = new ArrayList<>();
    final List<String> errors = new ArrayList<>();

    @Override public boolean isDebugEnabled() { return false; }
    @Override public void debug(CharSequence c) {}
    @Override public void debug(CharSequence c, Throwable e) {}
    @Override public void debug(Throwable e) {}
    @Override public void debug(Supplier<String> c) {}
    @Override public void debug(Supplier<String> c, Throwable e) {}
    @Override public boolean isInfoEnabled() { return false; }
    @Override public void info(CharSequence c) { infos.add(String.valueOf(c)); }
    @Override public void info(CharSequence c, Throwable e) {}
    @Override public void info(Throwable e) {}
    @Override public void info(Supplier<String> c) {}
    @Override public void info(Supplier<String> c, Throwable e) {}
    @Override public boolean isWarnEnabled() { return true; }
    @Override public void warn(CharSequence c) { warnings.add(String.valueOf(c)); }
    @Override public void warn(CharSequence c, Throwable e) { warnings.add(c + " " + e); }
    @Override public void warn(Throwable e) { warnings.add(String.valueOf(e)); }
    @Override public void warn(Supplier<String> c) { warnings.add(c.get()); }
    @Override public void warn(Supplier<String> c, Throwable e) { warnings.add(c.get() + " " + e); }
    @Override public boolean isErrorEnabled() { return true; }
    @Override public void error(CharSequence c) { errors.add(String.valueOf(c)); }
    @Override public void error(CharSequence c, Throwable e) { errors.add(c + " " + e); }
    @Override public void error(Throwable e) { errors.add(String.valueOf(e)); }
    @Override public void error(Supplier<String> c) { errors.add(c.get()); }
    @Override public void error(Supplier<String> c, Throwable e) { errors.add(c.get() + " " + e); }
}
