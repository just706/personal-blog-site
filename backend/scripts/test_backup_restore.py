"""Integration test. Uses only the explicitly named temporary Docker container."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

ROOT=Path(__file__).resolve().parents[1]
CONTAINER="just706-backup-test"
ID="12345678-1234-4234-8234-123456789abc"
def run(*cmd, input=None, ok=True):
    p=subprocess.run(cmd,input=input,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
    if (p.returncode == 0) != ok:
        raise AssertionError((cmd,p.returncode,p.stdout.decode(errors="replace"),p.stderr.decode(errors="replace")))
    return p.stdout
def sql(database, query):
    return run("docker","exec","-i",CONTAINER,"psql","-X","-v","ON_ERROR_STOP=1","-U","just706","-d",database,"-At","-c",query).decode().strip()
def tool(action,*args,ok=True):
    return run(sys.executable,str(ROOT/"scripts"/"backup_restore.py"),action,"--container",CONTAINER,"--user","just706","--backend-port","18080","--confirm-stopped",*args,ok=ok)
with tempfile.TemporaryDirectory() as tmp:
    root=Path(tmp)
    for migration in sorted((ROOT/"src"/"main"/"resources"/"db"/"migration").glob("*.sql")):
        run("docker","exec","-i",CONTAINER,"psql","-X","-v","ON_ERROR_STOP=1","-U","just706","-d","source_blog",input=migration.read_bytes())
    sql("source_blog",f"""
    INSERT INTO article_draft(slug,title,excerpt,category,tags,body) VALUES('article','draft-title','a','c','[]','draft');
    INSERT INTO article_publication(article_id,slug,title,excerpt,category,tags,body) VALUES(1,'article','public-title','a','c','[]','published');
    INSERT INTO project_draft(slug,name,subtitle,description,status,number,tags,body) VALUES('project','draft-project','s','d','active','01','[]','body');
    INSERT INTO project_publication(project_id,slug,name,subtitle,description,status,number,tags,body) VALUES(1,'project','public-project','s','d','active','01','[]','body');
    INSERT INTO media(id,content_type,original_name,size_bytes) VALUES('{ID}','image/png','test.png',4);
    INSERT INTO media_reference(media_id,content_kind,content_id) VALUES('{ID}','article',1);
    """)
    media=root/"original"; media.mkdir(); (media/ID).write_bytes(b"data")
    archive=root/"backup.zip"
    tool("backup","--database","source_blog","--media",str(media),"--output",str(archive))
    tool("backup","--database","source_blog","--media",str(media),"--output",str(archive),ok=False)
    run("docker","exec",CONTAINER,"createdb","-U","just706","restore_blog")
    dest=root/"restored"
    tool("restore","--database","restore_blog","--media",str(dest),"--input",str(archive))
    assert (dest/ID).read_bytes()==b"data"
    assert sql("restore_blog","SELECT title FROM article_draft")=="draft-title"
    assert sql("restore_blog","SELECT title FROM article_publication")=="public-title"
    assert sql("restore_blog","SELECT name FROM project_publication")=="public-project"
    assert sql("restore_blog","SELECT count(*) FROM media_reference")=="1"
    tool("restore","--database","restore_blog","--media",str(root/"second"),"--input",str(archive),ok=False)
    with zipfile.ZipFile(archive) as z:
        entries={name:z.read(name) for name in z.namelist()}
    entries["media/"+ID]=b"tampered"
    bad=root/"corrupt.zip"
    with zipfile.ZipFile(bad,"w") as z:
        for name,value in entries.items(): z.writestr(name,value)
    run("docker","exec",CONTAINER,"createdb","-U","just706","invalid_blog")
    tool("restore","--database","invalid_blog","--media",str(root/"badmedia"),"--input",str(bad),ok=False)
    assert sql("invalid_blog","SELECT count(*) FROM information_schema.tables WHERE table_schema='public'")=="0"
    (media/ID).unlink()
    tool("backup","--database","source_blog","--media",str(media),"--output",str(root/"missing.zip"),ok=False)
    print("Backup and restore integration checks passed")
