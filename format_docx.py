import os
import docx
from docx.shared import Pt
from docx.oxml.ns import qn

def apply_formatting(doc_path):
    doc = docx.Document(doc_path)
    
    for para in doc.paragraphs:
        for run in para.runs:
            run.font.size = Pt(12)
            run.font.name = 'Times New Roman'
            run._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')

    for table in doc.tables:
        for row in table.rows:
            for cell in row.cells:
                for para in cell.paragraphs:
                    for run in para.runs:
                        run.font.size = Pt(12)
                        run.font.name = 'Times New Roman'
                        run._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')

    style = doc.styles['Normal']
    font = style.font
    font.size = Pt(12)
    font.name = 'Times New Roman'
    font._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')
    
    doc.save(doc_path)

if __name__ == '__main__':
    doc_path = r'C:\Users\hp\.gemini\antigravity\brain\8a245970-2f92-45e5-bb7b-fa4fc07fbcf6\毕业论文初稿_匠心坊_万字精排版.docx'
    apply_formatting(doc_path)
