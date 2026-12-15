from pathlib import Path
from docx import Document
from docx.shared import Inches, Pt, RGBColor
from reportlab.pdfgen.canvas import Canvas
from reportlab.lib.utils import simpleSplit
from PIL import Image
pages=[
("ResolveFlow","A Java service desk for teams","Developed by Ayush Pawar","A workspace keeps one company's requests together. An administrator creates accounts, an agent takes ownership, and a requester follows a ticket through resolution.","Start with JDK 21. Extract the project and run java ResolveFlow.java from its folder. Open http://127.0.0.1:8787 in a browser. Keep the terminal open while using the desk. Stop it with Ctrl+C."),
("Sign in and register","01   /   ACCESS","First visit","Select Create a workspace. Enter a company name, a unique email and a password of at least ten characters. This first account becomes administrator. Each email belongs to one workspace.","Returning users sign in with their email and password. Sign out ends the session. Sessions also expire after eight hours or when the server restarts."),
("Overview and team","02   /   OPERATIONS","Give each person the right access","Open Team to add an agent and a requester with separate email addresses. The administrator sets their passwords. Use fictional identities for demos. Agents handle workspace tickets. Requesters see only their own.","Overview counts open, active and resolved requests. Escalated items overlap the active queues. Select a count to inspect the matching tickets. Refresh for changes from teammates."),
("Create and find tickets","03   /   INTAKE","Example: restore report access","Choose New ticket. Describe who lost access, what changed and when the report is due. Select High for a four-hour target. Attach a file up to 500 KB if useful. Submit and locate the request under Tickets.","Search by number, title, description or owner. Combine status and priority filters to narrow the list. Overview shows at most six matching tickets."),
("Assign and resolve","04   /   WORKFLOW","Record the outcome","Open a ticket, choose an agent and set In progress. Save changes. Post a comment describing the fix, attach evidence if useful, then select Resolved and save. Activity history records the actor and timestamp.","A version changes after every event. If a colleague saved first, refresh and review their changes before retrying. Copy any unsaved reply before refreshing."),
("Escalations and sign-out","05   /   DEADLINES","Elapsed hours from creation","Critical requests have one hour, High four, Normal 24 and Low 72. A Java task checks every 15 seconds. Overdue unresolved tickets receive an audit event and enter Escalations. Refresh the queue to see them.","Resolution removes the item from the overdue view. Reopening retains the original deadline. Escalation is visible in the app and sends no email. Select Sign out to return to the login page."),
("Engineering notes","06   /   ARCHITECTURE","From browser to disk","HTML, CSS and JavaScript render the interface. The browser posts form fields to /api with X-Desk set to 1. Java HttpServer uses virtual threads. The server derives workspace and role from an HttpOnly SameSite session cookie.","ResolveFlow.java stores salted PBKDF2-HMAC-SHA256 password hashes and workspace records in desk.properties. Attachments are Base64 data. A synchronized transaction writes a temporary snapshot and atomically replaces the file. Run one instance per data directory."),
("Verification and limits","07   /   QUALITY","Local demonstration scope","DeskTest.java calls the Java service directly. It exercises workspace separation, requester access, assignment, stale edits, file submission, comments, resolution, escalation and sign-out. Run it in a fresh directory. It creates disposable test data.","The full workspace response includes visible attachments. Large queues will slow down. Before public hosting, replace file storage with a transactional database, separate file downloads, add TLS, rate limits, password recovery and backups. Browser and HTTP checks require a reachable local server.")]
doc=Document()
sec=doc.sections[0]
sec.page_width=Inches(8.5);sec.page_height=Inches(11)
sec.footer.paragraphs[0].text='ResolveFlow     /     Developed by Ayush Pawar'
pdf=Canvas('ResolveFlow.pdf',pagesize=(612,792))
pdf.setTitle('ResolveFlow | Service desk guide')
def page(title,tag,lead,body,end,img=None):
 if len(doc.paragraphs):doc.add_page_break()
 pdf.setFillColorRGB(.10,.14,.28);pdf.rect(0,670,612,122,fill=1,stroke=0)
 pdf.setFillColorRGB(.65,.81,1);pdf.setFont('Helvetica-Bold',11);pdf.drawString(48,748,tag)
 pdf.setFillColorRGB(1,1,1);pdf.setFont('Helvetica-Bold',28);pdf.drawString(48,697,title)
 doc.add_paragraph(tag,'Subtitle');doc.add_heading(title,1)
 y=620
 for j,s in enumerate([lead,body,end]):
  font,size=('Helvetica-Bold',17) if j==0 else ('Helvetica',13)
  doc.add_paragraph(s,'Heading 2' if j==0 else 'Normal')
  pdf.setFillColorRGB(.25,.31,.76) if j==0 else pdf.setFillColorRGB(.11,.17,.28)
  pdf.setFont(font,size)
  for line in simpleSplit(s,font,size,504):
   pdf.drawString(48,y,line);y-=22
  y-=20
 if img:
  width,height=Image.open(img).size
  scale=min(500/width,480/height)
  pdf.drawImage(str(img),48,90,width*scale,height*scale)
  doc.add_picture(str(img),width=Inches(min(6,6*width/height)))
 pdf.setFont('Helvetica',10);pdf.drawString(48,38,'RESOLVEFLOW     /     Developed by Ayush Pawar');pdf.drawString(540,38,str(pdf.getPageNumber()))
 pdf.showPage()
for row in pages:page(*row)
for f in sorted(Path('screens').glob('*.png')):page(f.stem[3:],'WALKTHROUGH','ResolveFlow service desk','','',f)
doc.save('ResolveFlow.docx');pdf.save()
