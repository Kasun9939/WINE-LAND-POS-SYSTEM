"""Inline the KiwiTill static files into one self-contained demo page (mock API instead of the real one)."""
import pathlib
import sys

static = pathlib.Path(sys.argv[1])
out = pathlib.Path(sys.argv[2])

html = (static / "index.html").read_text(encoding="utf-8")
css = (static / "css/app.css").read_text(encoding="utf-8")
mock = (static / "js/mock-api.js").read_text(encoding="utf-8")
app = (static / "js/app.js").read_text(encoding="utf-8")

html = html.replace('<link rel="stylesheet" href="css/app.css">', "<style>\n" + css + "\n</style>")
html = html.replace('<script src="js/api.js"></script>', "<script>\n" + mock + "\n</script>")
html = html.replace('<script src="js/app.js"></script>', "<script>\n" + app + "\n</script>")
html = html.replace("<title>KiwiTill POS</title>", "<title>KiwiTill POS demo</title>")
assert 'src="js/' not in html and 'href="css/' not in html
out.write_text(html, encoding="utf-8")
print(f"wrote {out} ({len(html):,} bytes)")
