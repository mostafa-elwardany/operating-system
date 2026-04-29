package memory;

public class MemoryWord {
    private String key;
    private Object value;

    public MemoryWord() {
        this.key = null;
        this.value = null;
    }

    public MemoryWord(String key, Object value) {
        this.key = key;
        this.value = value;
    }

    public String getKey() { return key; }
    public Object getValue() { return value; }
    public void setKey(String key) { this.key = key; }
    public void setValue(Object value) { this.value = value; }

    public boolean isEmpty() {
        return key == null && value == null;
    }

    public void clear() {
        this.key = null;
        this.value = null;
    }

    
    public String toDisplayString(int maxLen) {
        if (isEmpty()) return "EMPTY";
        String k = key != null ? key : "";
        String v = value != null ? value.toString() : "";
        String full = k + " = " + v;
        if (full.length() > maxLen) return full.substring(0, maxLen - 2) + "..";
        return full;
    }

    @Override
    public String toString() {
        if (isEmpty()) return "[ EMPTY ]";
        return "[" + key + " = " + value + "]";
    }
}
