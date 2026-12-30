"""Makes the PDF of the technical document (from its .md) and of the slides (from their .html).

Run after changing one of them:  python Documentation/build_pdf.py
Needs only Python and Microsoft Edge or Google Chrome.
"""
import re
import shutil
import subprocess
import tempfile
from html import escape
from pathlib import Path

HERE = Path(__file__).resolve().parent
TECHNICAL = HERE / "Technical-Document" / "GreenCity_Technical_Document.md"
SLIDES = HERE / "Presentation" / "GreenCity_Validation1_Slides.html"
BROWSERS = [r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
            r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
            r"C:\Program Files\Google\Chrome\Application\chrome.exe",
            "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
            shutil.which("google-chrome") or "", shutil.which("chromium") or ""]


def inline(t):
    codes=[]
    def keep(m): codes.append('<code>'+escape(m[1])+'</code>'); return f'\0{len(codes)-1}\0'
    t=escape(re.sub(r'`([^`]+)`',keep,t),quote=False)
    t=re.sub(r'\*\*(.+?)\*\*',r'<strong>\1</strong>',t); t=re.sub(r'\*(.+?)\*',r'<em>\1</em>',t)
    return re.sub('\0(\\d+)\0',lambda m:codes[int(m[1])],t)
def convert(md):
    out=[];L=md.split('\n');i=0;fig=0
    while i<len(L):
        l=L[i]
        if not l.strip() or l.strip()=='---': i+=1; continue
        if m:=re.match(r'(#+) (.*)',l): n=len(m[1]); out.append(f'<h{n}>{inline(m[2])}</h{n}>'); i+=1; continue
        if m:=re.match(r'!\[(.*?)\]\((.*?)\)',l):
            fig+=1; wide=' wide' if 'class' in m[2] or 'archi' in m[2] else ' tall' if 'sequence' in m[2] else ''
            u=(TECHNICAL.parent / m[2]).resolve().as_uri(); out.append(f'<figure class="f{wide}"><img src="{u}"><figcaption>Figure {fig}: {m[1]}</figcaption></figure>'); i+=1; continue
        if l.startswith('|'):
            rows=[]
            while i<len(L) and L[i].startswith('|'): rows.append([c.strip() for c in L[i].strip().strip('|').split('|')]); i+=1
            out.append('<table><thead><tr>'+''.join(f'<th>{inline(c)}</th>' for c in rows[0])+'</tr></thead><tbody>'+''.join('<tr>'+''.join(f'<td>{inline(c)}</td>' for c in r)+'</tr>' for r in rows[2:])+'</tbody></table>'); continue
        if m:=re.match(r'(- |\d+\. )',l):
            tag='ul' if m[1]=='- ' else 'ol'; items=[]
            while i<len(L) and re.match(r'(- |\d+\. )',L[i]): items.append(re.sub(r'^(- |\d+\. )','',L[i])); i+=1
            out.append(f'<{tag}>'+''.join(f'<li>{inline(x)}</li>' for x in items)+f'</{tag}>'); continue
        para=[]
        while i<len(L) and L[i].strip() and not re.match(r'(#|\||- |\d+\. |!\[|---)',L[i]): para.append(inline(L[i].rstrip())+('<br>' if L[i].endswith('  ') else '')); i+=1
        out.append('<p>'+' '.join(para)+'</p>')
    return '\n'.join(out)
CSS='''@page{size:A4;margin:16mm 15mm} @page wide{size:A4 landscape;margin:10mm}
body{font:10.5pt/1.5 "Segoe UI",Arial,sans-serif;color:#1e293b;margin:0} h1{color:#0f766e;font-size:22pt;line-height:1.2;margin:0 0 8pt;border-bottom:2.5pt solid #0f766e;padding-bottom:8pt}
h2{color:#0f766e;font-size:15pt;margin:20pt 0 6pt;border-bottom:1px solid #cbd5e1;padding-bottom:3pt} h3{font-size:12pt;margin:14pt 0 4pt} h2,h3{break-after:avoid} p{margin:5pt 0} li{margin:2pt 0}
table{width:100%;border-collapse:collapse;font-size:8.6pt;line-height:1.4;margin:7pt 0} th,td{border:1px solid #cbd5e1;padding:4pt 5pt;text-align:left;vertical-align:top;overflow-wrap:break-word} td:nth-child(n+2) code{overflow-wrap:anywhere} th{background:#e2e8f0} tr{break-inside:avoid} thead{display:table-header-group}
code{font:.9em Consolas,monospace;background:#f1f5f9;padding:0 2pt;border-radius:2pt} figure{margin:8pt 0;text-align:center;break-inside:avoid} img{max-width:100%} figcaption{font-style:italic;font-size:9pt;color:#475569}
.wide{page:wide;break-before:page;break-after:page;margin:0} .wide img{max-height:172mm} .tall{break-before:page} .tall img{max-height:250mm}'''

def print_pdf(page: Path, pdf: Path, folder: str) -> None:
    browser = next((b for b in BROWSERS if b and Path(b).exists()), None)
    if browser is None:
        raise SystemExit("Microsoft Edge or Google Chrome was not found")
    before = pdf.stat().st_mtime_ns if pdf.exists() else 0
    subprocess.run([browser, "--headless", "--disable-gpu", "--no-pdf-header-footer", f"--user-data-dir={folder}/profile",
                    f"--print-to-pdf={pdf}", page.as_uri()], capture_output=True, timeout=120)
    if not pdf.exists() or pdf.stat().st_mtime_ns == before:
        raise SystemExit(f"{pdf.name} was not written. Close it if it is open, then try again")
    print("Written:", pdf)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as folder:
        page = Path(folder) / "document.html"
        page.write_text('<!DOCTYPE html><meta charset="utf-8"><title>GreenCity Technical Document</title>'
                        f"<style>{CSS}</style>{convert(TECHNICAL.read_text(encoding='utf-8'))}", encoding="utf-8")
        print_pdf(page, TECHNICAL.with_suffix(".pdf"), folder)
        print_pdf(SLIDES, SLIDES.with_suffix(".pdf"), folder)
