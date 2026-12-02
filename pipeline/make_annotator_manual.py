"""Generate the annotator manual (DOCX + PDF) for the ENSEF gold standard."""
import os
import pathlib
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.pagesizes import A4
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.lib import colors
from xml.sax.saxutils import escape

OUT = pathlib.Path(os.environ.get('ENSEF_HOME', '.')) / 'gold'

# (kind, content): h1/h2 headings, p paragraph, b bullet, t table (list of rows)
M = [
('h1', 'ENSEF Gold Standard: Annotator Manual'),
('p', 'Version 1.0, December 2026. Please read the whole manual once before you start (about 15 minutes).'),

('h2', '1. Purpose'),
('p', 'You will create a "gold standard": for each preference collected from Facebook, you record the DBpedia entity that the user most likely meant. The gold standard is used to measure how often ENSEF and other systems (REL, a keyword-search baseline) link a preference to the correct entity. This measures correctness (precision, recall and F1), which the reviewers asked for.'),
('p', 'Your labels must be independent: do not look at any system output, do not use any entity-linking tool, and do not discuss individual items with the other annotator until both of you have finished.'),

('h2', '2. What you receive'),
('b', 'annotation_sheet_A.xlsx (annotator A) or annotation_sheet_B.xlsx (annotator B): 400 rows, one preference per row.'),
('b', 'Columns you READ: item_no, pref_id, source, name, category.'),
('b', 'Columns you FILL: gold_uri, kind, confidence, notes.'),
('b', 'Do not change, sort, delete or add rows, and do not edit the read-only columns.'),
('t', [['Column', 'Meaning'],
       ['source', '"page" = a Facebook page the user liked; "favorite" = free text the user typed in the profile (interests, music, movies, TV, sports)'],
       ['name', 'The page name or the favorite text, exactly as collected'],
       ['category', 'Facebook page category (for pages) or profile field (for favorites); use it as context'],
       ['gold_uri', 'The DBpedia URI of the intended entity, or NIL'],
       ['kind', 'individual, class or NIL'],
       ['confidence', 'high, medium or low'],
       ['notes', 'Optional: alternatives you considered, reasons for NIL, etc.']]),

('h2', '3. How to find the entity (step by step)'),
('b', 'Step 1: Read the name and the category. Decide what the user meant (a band, a film, a sports team, a person, a place, a brand, a general topic, ...).'),
('b', 'Step 2: Search the English Wikipedia (https://en.wikipedia.org) for that thing. If the name is Turkish or another language, search the English Wikipedia for the same thing; if there is no English article, try the Turkish Wikipedia and use the English equivalent if one exists via "Languages" in the article sidebar.'),
('b', 'Step 3: Open the article. The DBpedia URI is http://dbpedia.org/resource/ followed by the article title with spaces replaced by underscores. Example: Wikipedia "Chicago Bulls" -> http://dbpedia.org/resource/Chicago_Bulls.'),
('b', 'Step 4: Use the title of the article you land on after any redirect. If "Fenerbahce" redirects to "Fenerbahçe S.K.", use http://dbpedia.org/resource/Fenerbahçe_S.K. (special characters such as ç are fine).'),
('b', 'Step 5: If the URL contains a section (#...), drop the section: use the article only.'),
('b', 'Step 6: Fill kind and confidence, and add a note if the decision was not obvious.'),
('p', 'You may also check https://dbpedia.org/page/<Title> to confirm the resource exists. Do not use DBpedia Spotlight, REL, Google Knowledge Graph, ChatGPT or any other automatic linker.'),

('h2', '4. Decision rules'),
('h3', '4.1 Concrete things -> kind = individual'),
('p', 'A named band, artist, film, TV series, book, game, team, club, company, brand, place, event, person or organisation. Use the dbr: resource URI.'),
('t', [['name', 'category', 'gold_uri', 'kind'],
       ['Chicago Bulls', 'Sports Team', 'http://dbpedia.org/resource/Chicago_Bulls', 'individual'],
       ['Metallica', 'music', 'http://dbpedia.org/resource/Metallica', 'individual'],
       ['The Big Bang Theory', 'television', 'http://dbpedia.org/resource/The_Big_Bang_Theory', 'individual']]),
('h3', '4.2 General topics and concepts'),
('p', 'If the preference names a general topic ("basketball", "photography", "rock music", "cooking"), use the dbr: resource of that topic and kind = individual. Use kind = class ONLY when the text names a type of thing that exists as a DBpedia ontology class (http://dbpedia.org/ontology/...), e.g. "Basketball Team" -> http://dbpedia.org/ontology/BasketballTeam. When unsure between a topic resource and an ontology class, prefer the topic resource (dbr:) and write the class in notes.'),
('t', [['name', 'category', 'gold_uri', 'kind'],
       ['basketball', 'interests', 'http://dbpedia.org/resource/Basketball', 'individual'],
       ['rock music', 'music', 'http://dbpedia.org/resource/Rock_music', 'individual'],
       ['Basketball Team', 'Community', 'http://dbpedia.org/ontology/BasketballTeam', 'class']]),
('h3', '4.3 Ambiguous names: use the category'),
('p', 'Choose the meaning that fits the category. "Queen" with category music -> the band (http://dbpedia.org/resource/Queen_(band)), not the monarch. "Nirvana" with category music -> http://dbpedia.org/resource/Nirvana_(band), not the religious concept. If the category does not settle the meaning, pick the most likely reading, set confidence to low and explain in notes.'),
('h3', '4.4 Fan pages, groups and slogans'),
('p', 'Pages such as "Galatasaray Fans", "I love Tarkan" or "Metallica Türkiye" are about the thing they celebrate: link to that thing (Galatasaray S.K., Tarkan, Metallica). If the page is about a local community, a small business, a private group or a joke/slogan with no Wikipedia article (e.g. "Bornova Kahvaltı Keyfi", "Ders çalışmak istemeyenler"), use NIL.'),
('h3', '4.5 NIL'),
('p', 'Use gold_uri = NIL and kind = NIL when: no Wikipedia/DBpedia article corresponds to what the user meant; the text is unreadable, an emoji, a number or a single letter; or the text is so ambiguous that no reading is clearly most likely. Do not force a weak match: a wrong gold label is worse than NIL.'),
('h3', '4.6 One entity per row'),
('p', 'If the text names several things ("Metallica, Iron Maiden"), choose the first one and mention the others in notes. If it names one thing plus noise ("Tarkan ♥♥♥"), ignore the noise.'),
('h3', '4.7 Spelling, transliteration and lower case'),
('p', 'Ignore typos, missing Turkish characters and capitalisation if the intended entity is clear ("fenerbahce", "tarkan", "metalica"). Lower your confidence if you are guessing.'),

('h2', '5. Confidence'),
('t', [['Value', 'Use when'],
       ['high', 'You are sure this is the entity the user meant'],
       ['medium', 'Most likely correct, but another reading is possible'],
       ['low', 'A best guess; you would not be surprised to be wrong']]),

('h2', '6. Practical tips'),
('b', 'Expected time: 30-45 seconds per item on average, about 3-5 hours in total. Work in sessions of about one hour.'),
('b', 'Copy the URI as text (no hyperlinks, no trailing spaces).'),
('b', 'Save often. Keep the file name unchanged.'),
('b', 'If you find a problem in the sheet (empty name, broken characters), write it in notes and continue.'),
('b', 'Work alone. Do not compare answers with the other annotator until both sheets are returned.'),

('h2', '7. After both sheets are returned'),
('b', 'Agreement between the annotators is computed automatically (Cohen\'s kappa).'),
('b', 'Items where the two annotators disagree are listed in adjudication.xlsx. Both annotators discuss each item and write the agreed answer in final_uri. Unresolved items are removed from the evaluation and reported.'),
('b', 'Later, a short second sheet (DAKICK check) asks only yes/no questions: "Does this DAKICK entity refer to the same thing as the gold entity?"'),

('h2', '8. Checklist before returning your sheet'),
('b', 'All 400 rows have gold_uri (a URI or NIL), kind and confidence.'),
('b', 'Every URI starts with http://dbpedia.org/resource/ or http://dbpedia.org/ontology/, or is NIL.'),
('b', 'kind is NIL exactly when gold_uri is NIL.'),
('b', 'No rows were sorted, deleted or added.'),
('p', 'Questions: contact the corresponding author.'),
]

def docx():
    d = Document()
    for s in d.sections: s.left_margin = s.right_margin = Cm(2.2); s.top_margin = s.bottom_margin = Cm(2)
    st = d.styles['Normal']; st.font.name = 'Calibri'; st.font.size = Pt(10.5)
    for k, c in M:
        if k == 'h1': d.add_heading(c, 0)
        elif k == 'h2': d.add_heading(c, 1)
        elif k == 'h3': d.add_heading(c, 2)
        elif k == 'p': d.add_paragraph(c)
        elif k == 'b': d.add_paragraph(c, style='List Bullet')
        elif k == 't':
            tb = d.add_table(rows=0, cols=len(c[0])); tb.style = 'Light Grid Accent 1'
            for i, row in enumerate(c):
                cells = tb.add_row().cells
                for j, v in enumerate(row):
                    cells[j].text = v
                    if i == 0:
                        for r in cells[j].paragraphs[0].runs: r.bold = True
            d.add_paragraph()
    d.save(OUT / 'Annotator_Manual.docx')

def pdf():
    F = '/System/Library/Fonts/Supplemental/'
    pdfmetrics.registerFont(TTFont('A', F + 'Arial.ttf')); pdfmetrics.registerFont(TTFont('AB', F + 'Arial Bold.ttf'))
    base = ParagraphStyle('b', fontName='A', fontSize=10, leading=13.5, spaceAfter=5)
    H1 = ParagraphStyle('h1', parent=base, fontName='AB', fontSize=17, leading=21, spaceAfter=8)
    H2 = ParagraphStyle('h2', parent=base, fontName='AB', fontSize=12.5, leading=16, spaceBefore=8, spaceAfter=4, textColor=colors.HexColor('#1F4E79'))
    H3 = ParagraphStyle('h3', parent=base, fontName='AB', fontSize=10.5, spaceBefore=4, spaceAfter=2)
    BL = ParagraphStyle('bl', parent=base, leftIndent=12, bulletIndent=2, spaceAfter=3)
    cell = ParagraphStyle('c', parent=base, fontSize=8.6, leading=11, spaceAfter=0)
    story = []
    for k, c in M:
        if k == 'h1': story.append(Paragraph(escape(c), H1))
        elif k == 'h2': story.append(Paragraph(escape(c), H2))
        elif k == 'h3': story.append(Paragraph(escape(c), H3))
        elif k == 'p': story.append(Paragraph(escape(c), base))
        elif k == 'b': story.append(Paragraph(escape(c), BL, bulletText='•'))
        elif k == 't':
            data = [[Paragraph(('<b>%s</b>' if i == 0 else '%s') % escape(v), cell) for v in row] for i, row in enumerate(c)]
            w = 17.0 * cm / len(c[0])
            widths = [w] * len(c[0]) if len(c[0]) != 2 else [3.2 * cm, 13.8 * cm]
            if len(c[0]) == 4: widths = [3.3 * cm, 2.6 * cm, 8.6 * cm, 2.5 * cm]
            t = Table(data, colWidths=widths)
            t.setStyle(TableStyle([('GRID', (0, 0), (-1, -1), 0.4, colors.grey), ('BACKGROUND', (0, 0), (-1, 0), colors.HexColor('#DDEBF7')),
                                   ('VALIGN', (0, 0), (-1, -1), 'TOP')]))
            story += [t, Spacer(1, 6)]
    SimpleDocTemplate(str(OUT / 'Annotator_Manual.pdf'), pagesize=A4, leftMargin=2 * cm, rightMargin=2 * cm, topMargin=1.8 * cm,
                      bottomMargin=1.8 * cm, title='ENSEF Gold Standard - Annotator Manual').build(story)

docx(); pdf(); print('ok', OUT)
