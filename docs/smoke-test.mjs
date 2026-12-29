import assert from 'node:assert/strict'
const base=process.env.SQLAGENT_BASE_URL||'http://localhost:3000'
async function request(path,method='GET',body,token,expected=200){
 const response=await fetch(base+'/api'+path,{method,headers:{...(body!==undefined?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})},...(body!==undefined?{body:JSON.stringify(body)}:{})})
 const data=await response.json()
 assert.equal(response.status,expected,JSON.stringify(data))
 return data
}
const tag=Date.now()
const a=await request('/auth/register','POST',{name:'Smoke Test A',email:'test-a-'+tag+'@example.test',password:'LocalSmokeTest2026!'})
const b=await request('/auth/register','POST',{name:'Smoke Test B',email:'test-b-'+tag+'@example.test',password:'LocalSmokeTest2026!'})
assert.equal((await request('/status','GET',undefined,a.token)).mode,'demo','Run smoke test only in demo mode')
const schema=await request('/schema','GET',undefined,a.token)
assert.equal(schema.length,4)
const query=await request('/queries','POST',{prompt:'Show the top 5 highest-paid employees'},a.token)
const result=await request('/queries/'+query.id+'/execute','POST',undefined,a.token)
assert.equal(result.rows.length,5)
assert.equal(result.rows[0][0],'Siddhartha')
await request('/queries/'+query.id+'/execute','POST',undefined,b.token,404)
const saved=await request('/queries/'+query.id+'/favorite','PATCH',{favorite:true},a.token)
assert(Boolean(saved.favorite))
await request('/queries','POST',{prompt:'Delete all employees'},a.token,422)
await request('/queries','GET',undefined,undefined,401)
await request('/queries/'+query.id,'DELETE',undefined,a.token)
console.log('Smoke checks passed.')
