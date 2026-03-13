import os
import pypandoc
import sys

def combine_and_convert():
    dir_path = r'C:\Users\hp\.gemini\antigravity\brain\8a245970-2f92-45e5-bb7b-fa4fc07fbcf6'
    p1 = os.path.join(dir_path, 'thesis_part1.md')
    p2 = os.path.join(dir_path, 'thesis_part2.md')
    p3 = os.path.join(dir_path, 'thesis_part3.md')
    out_md = os.path.join(dir_path, 'thesis_draft.md')
    out_docx = os.path.join(dir_path, '毕业论文初稿_匠心坊_万字精排版.docx')
    
    with open(out_md, 'w', encoding='utf-8') as outfile:
        for fname in [p1, p2, p3]:
            if os.path.exists(fname):
                with open(fname, 'r', encoding='utf-8') as infile:
                    outfile.write(infile.read())
                    outfile.write('\n\n```{=openxml}\n<w:p><w:r><w:br w:type="page"/></w:r></w:p>\n```\n\n')

    pypandoc.convert_file(out_md, 'docx', outputfile=out_docx)

if __name__ == '__main__':
    combine_and_convert()
