#!/usr/bin/env python3
"""Real cross-service test: five JVM processes, four PostgreSQL DBs, Kafka.
Build first: ./gradlew :services:gateway:bootJar :services:identity:bootJar :services:training:bootJar :services:progression:bootJar :services:leaderboard:bootJar
Run: JAVA_HOME=/path/to/jdk21 python3 scripts/microservices_e2e.py
Only containers created by this script are removed; logs are retained in a temp dir.
"""
import json, os, pathlib, socket, subprocess, tempfile, time, urllib.request, urllib.error, uuid
ROOT=pathlib.Path(__file__).resolve().parents[1]
JAVA=str(pathlib.Path(os.environ['JAVA_HOME'])/'bin/java')
PREFIX='soroban-e2e-'+uuid.uuid4().hex[:8]
LOG=pathlib.Path(tempfile.mkdtemp(prefix=PREFIX)); PROCS={}; CONTAINERS=[]; CONFIG={}
def port():
 with socket.socket() as s:s.bind(('127.0.0.1',0));return s.getsockname()[1]
def docker(*args,**kwargs):return subprocess.check_output(['docker',*args],text=True,**kwargs).strip()
def start_container(name,args):
 CONTAINERS.append(name);docker('run','-d','--name',name,*args)
def wait(description,predicate,seconds=90):
 deadline=time.monotonic()+seconds;last=None
 while time.monotonic()<deadline:
  try:
   result=predicate()
   if result:return result
  except Exception as e:last=e
  time.sleep(.5)
 raise AssertionError(f'Timeout: {description}; last={last}; logs={LOG}')
def http(base,path,body=None,token=None,method=None):
 headers={'Content-Type':'application/json'}
 if token:headers['Authorization']='Bearer '+token
 req=urllib.request.Request(base+path,data=None if body is None else json.dumps(body).encode(),headers=headers,method=method)
 try:
  with urllib.request.urlopen(req,timeout=12) as res:return res.status,json.load(res)
 except urllib.error.HTTPError as e:
  raw=e.read();return e.code,json.loads(raw) if raw else {}
def launch(role):
 env=CONFIG[role];log=open(LOG/(role+'.log'),'ab')
 PROCS[role]=subprocess.Popen([JAVA,'-Xmx192m','-jar',str(ROOT/f'services/{role}/build/libs/app.jar')],env=env,stdout=log,stderr=subprocess.STDOUT)
 log.close()
 wait(role+' HTTP readiness',lambda:http('http://127.0.0.1:'+env['SERVER_PORT'],'/actuator/health')[0]==200)
def stop(role):
 p=PROCS.pop(role);p.terminate()
 try:p.wait(timeout=45)
 except subprocess.TimeoutExpired:p.kill();p.wait();raise AssertionError(role+' failed graceful shutdown')
def run():
 kafka_port=port();kafka=PREFIX+'-kafka'
 start_container(kafka,['-p',f'{kafka_port}:9092','-e','KAFKA_NODE_ID=1','-e','KAFKA_PROCESS_ROLES=broker,controller','-e','KAFKA_LISTENERS=PLAINTEXT://:9092,CONTROLLER://:9093','-e',f'KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://127.0.0.1:{kafka_port}','-e','KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT','-e','KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER','-e','KAFKA_CONTROLLER_QUORUM_VOTERS=1@localhost:9093','-e','KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1','-e','KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS=0','apache/kafka:4.2.0'])
 roles=['identity','training','progression','leaderboard'];grpc={role:port() for role in roles}
 for role in [*roles,'gateway']:
  env=os.environ.copy();env.update({'SERVER_PORT':str(port()),'SOROBAN_JWT_SECRET':'e2e-secret-32-bytes-minimum-for-testing-only','KAFKA_BOOTSTRAP_SERVERS':f'127.0.0.1:{kafka_port}'})
  env.update({r.upper()+'_ADDRESS':f'127.0.0.1:{p}' for r,p in grpc.items()})
  if role!='gateway':
   dbport=port();name=PREFIX+'-'+role
   start_container(name,['-p','5432','-e','POSTGRES_USER=soroban','-e','POSTGRES_PASSWORD=soroban-test','-e','POSTGRES_DB='+role,'postgres:17-alpine'])
   dbport=int(docker('port',name,'5432/tcp').splitlines()[0].rsplit(':',1)[1])
   wait(role+' database',lambda: subprocess.run(['docker','exec',name,'pg_isready','-U','soroban','-d',role],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL).returncode==0)
   env.update({'DATABASE_URL':f'jdbc:postgresql://127.0.0.1:{dbport}/{role}','DATABASE_USER':'soroban','DATABASE_PASSWORD':'soroban-test','SOROBAN_GRPC_PORT':str(grpc[role])})
  CONFIG[role]=env
 # Start concurrently; readiness checks follow, reducing cold-start time.
 for role in [*roles,'gateway']:
  log=open(LOG/(role+'.log'),'ab');PROCS[role]=subprocess.Popen([JAVA,'-Xmx192m','-jar',str(ROOT/f'services/{role}/build/libs/app.jar')],env=CONFIG[role],stdout=log,stderr=subprocess.STDOUT);log.close()
 for role in [*roles,'gateway']:wait(role+' ready',lambda r=role:http('http://127.0.0.1:'+CONFIG[r]['SERVER_PORT'],'/actuator/health')[0]==200)
 base='http://127.0.0.1:'+CONFIG['gateway']['SERVER_PORT']
 status,account=http(base,'/api/v1/auth/register',{'email':PREFIX+'@example.com','displayName':'Тест','password':'Soroban123'})
 assert status==201,(status,account)
 token=account['accessToken'];uid=account['user']['id']
 wait('registration event created profile',lambda:http(base,'/api/v1/me',token=token)[0]==200)
 status,session=http(base,'/api/v1/training/sessions',{'kind':'MULTIPLICATION','difficulty':3,'taskCount':5},token)
 assert status==201,(status,session)
 stop('progression')
 answers=[]
 for index in range(5):
  task=session['currentTask'];prompt=task['prompt'];answer=prompt['left']*prompt['right'];body={'taskIndex':index,'answer':answer,'elapsedMs':1200};answers.append(body)
  status,result=http(base,f"/api/v1/training/sessions/{session['sessionId']}/answers",body,token)
  assert status==200,(status,result)
  session=result['session']
 assert session['status']=='COMPLETED'
 print('PASS: training completes while progression is offline',flush=True)
 status,error=http(base,'/api/v1/me',token=token);assert status==503,(status,error)
 print('PASS: unavailable dependency returns 503 within timeout',flush=True)
 launch('progression')
 profile=wait('Kafka recovery applies XP',lambda:(lambda response:response[1] if response[0]==200 and response[1]['totalSessions']==1 else None)(http(base,'/api/v1/me',token=token)))
 assert profile['totalXp']>0
 wait('leaderboard catches up',lambda:(lambda response:response[0]==200 and any(x['userId']==uid and x['xp']==profile['totalXp'] for x in response[1]['entries']))(http(base,'/api/v1/leaderboard?period=ALL_TIME&limit=100',token=token)))
 print('PASS: training → Kafka → progression → Kafka → leaderboard',flush=True)
 status,duplicate=http(base,f"/api/v1/training/sessions/{session['sessionId']}/answers",answers[-1],token)
 assert status==200 and duplicate['duplicate'],(status,duplicate)
 assert http(base,'/api/v1/me',token=token)[1]['totalXp']==profile['totalXp']
 print('PASS: duplicate answer does not award XP twice',flush=True)
 stop('training')
 status,_=http(base,'/api/v1/training/drills',token=token);assert status==503,status
 print('PASS: unavailable gRPC training service returns 503',flush=True)
 print('ALL MICROSERVICE E2E CHECKS PASSED; logs:',LOG,flush=True)
try:run()
finally:
 for role in list(PROCS):
  try:stop(role)
  except Exception as e:print('Shutdown:',e)
 for name in CONTAINERS:subprocess.run(['docker','rm','-f',name],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
 print('Logs:',LOG)
